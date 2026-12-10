package com.safesphere.controller;

import com.safesphere.dto.DashboardDtos.DashboardSummaryResponse;
import com.safesphere.dto.DashboardDtos.IncidentRequest;
import com.safesphere.model.Incident;
import com.safesphere.model.NetworkLink;
import com.safesphere.model.NetworkNode;
import com.safesphere.model.OperatorNotification;
import com.safesphere.model.Role;
import com.safesphere.repository.*;
import com.safesphere.service.ActivityService;
import com.safesphere.service.RoutingService;
import com.safesphere.dto.RoutingDtos.DijkstraResult;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api")
public class DashboardController {

    private final NetworkNodeRepository nodeRepository;
    private final NetworkLinkRepository linkRepository;
    private final IncidentRepository incidentRepository;
    private final ActivityLogRepository activityLogRepository;
    private final ActivityService activityService;
    private final RoutingService routingService;
    private final OperatorNotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public DashboardController(NetworkNodeRepository nodeRepository,
                               NetworkLinkRepository linkRepository,
                               IncidentRepository incidentRepository,
                               ActivityLogRepository activityLogRepository,
                               ActivityService activityService,
                               RoutingService routingService,
                               OperatorNotificationRepository notificationRepository,
                               UserRepository userRepository) {
        this.nodeRepository = nodeRepository;
        this.linkRepository = linkRepository;
        this.incidentRepository = incidentRepository;
        this.activityLogRepository = activityLogRepository;
        this.activityService = activityService;
        this.routingService = routingService;
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    @GetMapping("/dashboard/summary")
    public DashboardSummaryResponse getSummary(Authentication auth) {
        List<NetworkNode> nodes = nodeRepository.findAll();
        List<NetworkLink> links = linkRepository.findAll();
        boolean isUser = hasRole(auth, "ROLE_VIEWER");
        List<Incident> allIncidents = incidentRepository.findAllByOrderByUpdatedAtDesc();
        List<Incident> incidents = isUser
                ? allIncidents.stream().filter(i -> auth.getName().equalsIgnoreCase(i.getCreatedBy())).toList()
                : allIncidents;

        long activeLinks = links.stream().filter(l -> "ACTIVE".equalsIgnoreCase(l.getStatus())).count();
        long failedLinks = links.size() - activeLinks;

        long activeIncidents = incidents.stream().filter(i -> "ACTIVE".equalsIgnoreCase(i.getStatus())).count();
        long resolvedIncidents = incidents.size() - activeIncidents;

        long criticalActive = incidents.stream()
                .filter(i -> "ACTIVE".equalsIgnoreCase(i.getStatus()) && "CRITICAL".equalsIgnoreCase(i.getSeverity()))
                .count();

        String networkStatus;
        if (failedLinks >= 3 || criticalActive >= 2) {
            networkStatus = "CRITICAL";
        } else if (failedLinks > 0 || activeIncidents > 0) {
            networkStatus = "DEGRADED";
        } else {
            networkStatus = "OPERATIONAL";
        }

        boolean isAdministrator = auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch("ROLE_ADMINISTRATOR"::equals);
        var recentActivities = isAdministrator
                ? activityLogRepository.findTop15ByOrderByCreatedAtDesc()
                : isUser
                    ? activityLogRepository.findTop15ByActorEmailIgnoreCaseAndCategoryNotOrderByCreatedAtDesc(auth.getName(), "SUPPORT")
                    : activityLogRepository.findTop15ByCategoryNotOrderByCreatedAtDesc("SUPPORT");

        return new DashboardSummaryResponse(
                nodes.size(),
                activeLinks,
                failedLinks,
                incidents.size(),
                activeIncidents,
                resolvedIncidents,
                networkStatus,
                nodes,
                links,
                incidents,
                recentActivities
        );
    }

    @GetMapping("/incidents")
    public List<Incident> listIncidents(Authentication auth) {
        List<Incident> incidents = incidentRepository.findAllByOrderByUpdatedAtDesc();
        return hasRole(auth, "ROLE_VIEWER")
                ? incidents.stream().filter(i -> auth.getName().equalsIgnoreCase(i.getCreatedBy())).toList()
                : incidents;
    }

    @PostMapping("/incidents")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','OPERATOR','VIEWER')")
    public ResponseEntity<Incident> createIncident(@Valid @RequestBody IncidentRequest req, Authentication auth) {
        String severity = validateSeverity(req.severity());

        Incident incident = new Incident(
                req.title().trim(),
                req.description().trim(),
                severity,
                "ACTIVE",
                req.locationNode().trim(),
                auth.getName()
        );
        if (req.incidentType() != null && !List.of("FIRE", "MEDICAL", "POLICE", "FLOOD", "OTHER").contains(req.incidentType().trim().toUpperCase()))
            throw new IllegalArgumentException("Incident type must be Fire, Medical, Police, Flood, or Other.");
        incident.setIncidentType(req.incidentType() == null ? "OTHER" : req.incidentType().trim().toUpperCase());
        incident.setAddress(req.address()); incident.setLandmark(req.landmark()); incident.setLocality(req.locality());
        incident.setLatitude(req.latitude()); incident.setLongitude(req.longitude());
        validateCoordinates(req.latitude(), req.longitude());
        if (req.photoDataUrl() != null && (!req.photoDataUrl().startsWith("data:image/") || req.photoDataUrl().length() > 1_500_000)) throw new IllegalArgumentException("Photo must be an image smaller than 1 MB.");
        incident.setPhotoDataUrl(req.photoDataUrl());
        Incident saved = incidentRepository.save(incident);
        notifyCitizen(saved, "Report received", "Your emergency report #" + saved.getId() + " was received and is awaiting review.", "REPORT_RECEIVED");
        activityService.logActivity("INCIDENT", auth.getName(),
                "Created incident #" + saved.getId() + " '" + saved.getTitle() + "' (" + severity + ").");
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @PutMapping("/incidents/{id}")
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public ResponseEntity<Incident> updateIncident(@PathVariable Long id,
                                                   @Valid @RequestBody IncidentRequest req,
                                                   Authentication auth) {
        Incident incident = incidentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Incident not found"));

        incident.setTitle(req.title().trim());
        incident.setDescription(req.description().trim());
        incident.setSeverity(validateSeverity(req.severity()));
        incident.setStatus(validateStatus(req.status()));
        incident.setLocationNode(req.locationNode().trim());
        incident.setUpdatedAt(Instant.now());

        Incident saved = incidentRepository.save(incident);
        notifyCitizen(saved, "Report updated", "Your incident report status is now " + saved.getStatus() + ".", "STATUS_UPDATE");
        activityService.logActivity("INCIDENT", auth.getName(),
                "Updated incident #" + saved.getId() + " '" + saved.getTitle() + "' -> " + saved.getStatus() + " (" + saved.getSeverity() + ").");
        return ResponseEntity.ok(saved);
    }

    @PostMapping("/incidents/{id}/resolve")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','OPERATOR')")
    public ResponseEntity<Incident> resolveIncident(@PathVariable Long id,
                                                    @RequestBody ResolveIncidentRequest req,
                                                    Authentication auth) {
        Incident incident = incidentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Incident not found"));
        if ("RESOLVED".equalsIgnoreCase(incident.getStatus())) {
            throw new IllegalArgumentException("This incident is already resolved.");
        }
        NetworkNode destination = nodeRepository.findAll().stream()
                .filter(node -> node.getCode().equalsIgnoreCase(req.destinationCode()))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Unknown destination node."));
        if (!destination.getName().equalsIgnoreCase(incident.getLocationNode())) {
            throw new IllegalArgumentException("The route destination must match the incident location.");
        }
        DijkstraResult route = routingService.runDijkstra(req.sourceCode(), req.destinationCode(), auth.getName(), true);
        if (!route.reachable()) {
            throw new IllegalArgumentException("Incident remains pending because no active route is available.");
        }
        incident.setStatus("RESOLVED");
        incident.setUpdatedAt(Instant.now());
        Incident saved = incidentRepository.save(incident);
        activityService.logActivity("INCIDENT", auth.getName(),
                "Resolved incident #" + saved.getId() + " '" + saved.getTitle() + "' after confirming route " + String.join(" -> ", route.path()) + ".");
        notifyCitizen(saved, "Emergency resolved", "Your incident report #" + saved.getId() + " was marked resolved.", "STATUS_UPDATE");
        return ResponseEntity.ok(saved);
    }

    public record ResolveIncidentRequest(String sourceCode, String destinationCode) {}

    @PutMapping("/incidents/{id}/citizen-location")
    @PreAuthorize("hasRole('VIEWER')")
    public ResponseEntity<Incident> correctCitizenLocation(@PathVariable Long id, @RequestBody LocationCorrection req, Authentication auth) {
        Incident incident = incidentRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Incident not found"));
        if (!incident.getCreatedBy().equalsIgnoreCase(auth.getName())) throw new org.springframework.security.access.AccessDeniedException("You can only update your own report.");
        if (!List.of("ACTIVE", "SUBMITTED", "VERIFIED").contains(incident.getStatus().toUpperCase())) throw new IllegalArgumentException("Location can no longer be changed after dispatch.");
        incident.setAddress(req.address()); incident.setLandmark(req.landmark()); incident.setLocality(req.locality());
        validateCoordinates(req.latitude(), req.longitude());
        incident.setLatitude(req.latitude()); incident.setLongitude(req.longitude()); incident.setUpdatedAt(Instant.now());
        activityService.logActivity("INCIDENT", auth.getName(), "Updated location for incident #" + incident.getId() + " '" + incident.getTitle() + "'.");
        return ResponseEntity.ok(incidentRepository.save(incident));
    }

    @PostMapping("/incidents/{id}/cancel")
    @PreAuthorize("hasRole('VIEWER')")
    public ResponseEntity<Incident> cancelCitizenIncident(@PathVariable Long id, Authentication auth) {
        Incident incident = incidentRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Incident not found"));
        if (!incident.getCreatedBy().equalsIgnoreCase(auth.getName())) throw new org.springframework.security.access.AccessDeniedException("You can only cancel your own report.");
        if (!List.of("ACTIVE", "SUBMITTED", "VERIFIED").contains(incident.getStatus().toUpperCase())) throw new IllegalArgumentException("This report can no longer be cancelled.");
        incident.setStatus("CANCELLED"); incident.setCancelledAt(Instant.now()); incident.setUpdatedAt(Instant.now());
        activityService.logActivity("INCIDENT", auth.getName(), "Cancelled incident #" + incident.getId() + " '" + incident.getTitle() + "'.");
        return ResponseEntity.ok(incidentRepository.save(incident));
    }
    public record LocationCorrection(String address, String landmark, String locality, Double latitude, Double longitude) {}

    @PutMapping("/incidents/{id}/feedback")
    @PreAuthorize("hasRole('VIEWER')")
    public ResponseEntity<Incident> saveFeedback(@PathVariable Long id, @RequestBody FeedbackRequest req, Authentication auth) {
        Incident incident = incidentRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Incident not found."));
        if (!incident.getCreatedBy().equalsIgnoreCase(auth.getName())) throw new org.springframework.security.access.AccessDeniedException("You can only update your own report.");
        if (!"RESOLVED".equalsIgnoreCase(incident.getStatus())) throw new IllegalArgumentException("Feedback is available after resolution.");
        if (req.feedback() == null || req.feedback().length() > 1000) throw new IllegalArgumentException("Feedback must be 1,000 characters or fewer.");
        incident.setResolutionFeedback(req.feedback().trim());
        return ResponseEntity.ok(incidentRepository.save(incident));
    }
    public record FeedbackRequest(String feedback) {}

    @GetMapping("/notifications")
    @PreAuthorize("isAuthenticated()")
    public List<OperatorNotification> getOperatorNotifications(Authentication auth) {
        return notificationRepository.findTop20ByRecipientEmailIgnoreCaseOrderByCreatedAtDesc(auth.getName());
    }

    @PostMapping("/notifications/{id}/read")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<OperatorNotification> markNotificationRead(@PathVariable Long id, Authentication auth) {
        OperatorNotification note = notificationRepository.findByIdAndRecipientEmailIgnoreCase(id, auth.getName())
                .orElseThrow(() -> new IllegalArgumentException("Notification not found."));
        note.setRead(true);
        return ResponseEntity.ok(notificationRepository.save(note));
    }

    @GetMapping("/incidents/{id}/timeline")
    @PreAuthorize("hasRole('VIEWER')")
    public List<IncidentTimelineEntry> citizenTimeline(@PathVariable Long id, Authentication auth) {
        Incident incident = incidentRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Incident not found."));
        if (!incident.getCreatedBy().equalsIgnoreCase(auth.getName())) throw new org.springframework.security.access.AccessDeniedException("You can only view your own report.");
        List<IncidentTimelineEntry> entries = new java.util.ArrayList<>();
        entries.add(new IncidentTimelineEntry(incident.getCreatedAt(), "Report submitted", "Your emergency report was received."));
        activityLogRepository.findAll().stream()
                .filter(a -> a.getMessage().contains("incident #" + incident.getId() + " ") && !a.getCreatedAt().isBefore(incident.getCreatedAt()))
                .forEach(a -> entries.add(new IncidentTimelineEntry(a.getCreatedAt(), a.getCategory(), a.getMessage())));
        if (incident.getStatus() != null && !"ACTIVE".equalsIgnoreCase(incident.getStatus()))
            entries.add(new IncidentTimelineEntry(incident.getUpdatedAt(), "Status: " + incident.getStatus(), "Latest incident status."));
        return entries.stream().distinct().sorted(java.util.Comparator.comparing(IncidentTimelineEntry::occurredAt)).toList();
    }
    public record IncidentTimelineEntry(Instant occurredAt, String title, String details) {}

    @PostMapping("/incidents/{id}/notify-operators")
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public ResponseEntity<Integer> notifyOperators(@PathVariable Long id, Authentication auth) {
        Incident incident = incidentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Incident not found"));
        if (!"ACTIVE".equalsIgnoreCase(incident.getStatus())) {
            throw new IllegalArgumentException("Only pending incidents can be sent to Operators.");
        }
        List<com.safesphere.model.User> operators = userRepository.findAllByRoleAndEnabledTrue(Role.OPERATOR);
        String message = "Pending " + incident.getSeverity().toLowerCase() + " incident at " + incident.getLocationNode() + ". Review the report and plan a response route.";
        notificationRepository.saveAll(operators.stream()
                .map(operator -> new OperatorNotification(operator.getEmail(), incident.getTitle(), message)).toList());
        activityService.logActivity("NOTIFICATION", auth.getName(),
                "Notified " + operators.size() + " active Operator account(s) about pending incident '" + incident.getTitle() + "'.");
        return ResponseEntity.ok(operators.size());
    }

    private boolean hasRole(Authentication auth, String role) {
        return auth.getAuthorities().stream().anyMatch(authority -> role.equals(authority.getAuthority()));
    }

    private String validateSeverity(String raw) {
        String val = raw.trim().toUpperCase();
        if (!List.of("CRITICAL", "WARNING", "NORMAL").contains(val)) {
            throw new IllegalArgumentException("Severity must be CRITICAL, WARNING, or NORMAL.");
        }
        return val;
    }

    private String validateStatus(String raw) {
        String val = raw.trim().toUpperCase();
        if (!List.of("ACTIVE", "RESOLVED").contains(val)) {
            throw new IllegalArgumentException("Status must be ACTIVE or RESOLVED.");
        }
        return val;
    }

    private void validateCoordinates(Double latitude, Double longitude) {
        if ((latitude == null) != (longitude == null)) throw new IllegalArgumentException("Latitude and longitude must be provided together.");
        if (latitude != null && (latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180))
            throw new IllegalArgumentException("Coordinates are outside the valid range.");
    }

    private void notifyCitizen(Incident incident, String title, String message, String type) {
        OperatorNotification note = new OperatorNotification(incident.getCreatedBy(), title, message);
        note.setIncidentId(incident.getId()); note.setNotificationType(type);
        notificationRepository.save(note);
    }
}
