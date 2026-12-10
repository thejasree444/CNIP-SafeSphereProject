package com.safesphere.config;

import com.safesphere.dto.AlgorithmDtos.CrcRequest;
import com.safesphere.dto.AlgorithmDtos.GoBackNRequest;
import com.safesphere.dto.AlgorithmDtos.LeakyBucketRequest;
import com.safesphere.model.*;
import com.safesphere.repository.*;
import com.safesphere.service.ActivityService;
import com.safesphere.service.AlgorithmService;
import com.safesphere.service.NetworkSimulationService;
import com.safesphere.service.RoutingService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final NetworkNodeRepository nodeRepository;
    private final NetworkLinkRepository linkRepository;
    private final IncidentRepository incidentRepository;
    private final TrafficSimulationMetricRepository metricRepository;
    private final PasswordEncoder passwordEncoder;
    private final RoutingService routingService;
    private final NetworkSimulationService networkSimulationService;
    private final AlgorithmService algorithmService;
    private final ActivityService activityService;

    @Value("${safesphere.admin.email}")
    private String adminEmail;

    @Value("${safesphere.admin.password}")
    private String adminPassword;

    @Value("${safesphere.admin.name}")
    private String adminName;

    @Value("${safesphere.admin.phone}")
    private String adminPhone;

    public DataInitializer(UserRepository userRepository,
                           NetworkNodeRepository nodeRepository,
                           NetworkLinkRepository linkRepository,
                           IncidentRepository incidentRepository,
                           TrafficSimulationMetricRepository metricRepository,
                           PasswordEncoder passwordEncoder,
                           RoutingService routingService,
                           NetworkSimulationService networkSimulationService,
                           AlgorithmService algorithmService,
                           ActivityService activityService) {
        this.userRepository = userRepository;
        this.nodeRepository = nodeRepository;
        this.linkRepository = linkRepository;
        this.incidentRepository = incidentRepository;
        this.metricRepository = metricRepository;
        this.passwordEncoder = passwordEncoder;
        this.routingService = routingService;
        this.networkSimulationService = networkSimulationService;
        this.algorithmService = algorithmService;
        this.activityService = activityService;
    }

    @Override
    public void run(String... args) {
        seedDefaultUsers();
        seedNetworkTopology();
        seedSampleIncidents();
        seedInitialSimulations();
    }

    private void seedDefaultUsers() {
        if (!userRepository.existsByEmailIgnoreCase(adminEmail)) {
            User admin = new User(
                    adminName,
                    adminEmail.toLowerCase(),
                    adminPhone,
                    passwordEncoder.encode(adminPassword),
                    Role.ADMINISTRATOR
            );
            userRepository.save(admin);
            activityService.logActivity("SYSTEM", admin.getEmail(), "Initialized default Administrator account.");
        }
    }

    private void seedNetworkTopology() {
        if (nodeRepository.count() == 0) {
            nodeRepository.saveAll(List.of(
                    new NetworkNode("ECC", "Emergency Control Center", "Control Hub", "ACTIVE", 320, 65),
                    new NetworkNode("POL", "Police Station", "Law Enforcement", "ACTIVE", 120, 145),
                    new NetworkNode("FIR", "Fire Station", "Fire & Rescue", "ACTIVE", 520, 145),
                    new NetworkNode("AMB", "Ambulance Unit", "Medical Dispatch", "ACTIVE", 155, 290),
                    new NetworkNode("FRT", "Field Response Team", "Mobile Unit", "ACTIVE", 320, 215),
                    new NetworkNode("SHL", "Emergency Shelter", "Relief Center", "ACTIVE", 485, 290)
            ));
        }

        if (linkRepository.count() == 0) {
            linkRepository.saveAll(List.of(
                    new NetworkLink("ECC", "POL", 2, 10, 50.0, "ACTIVE"),
                    new NetworkLink("ECC", "FIR", 3, 12, 45.0, "ACTIVE"),
                    new NetworkLink("ECC", "FRT", 4, 15, 30.0, "ACTIVE"),
                    new NetworkLink("POL", "AMB", 3, 14, 28.0, "ACTIVE"),
                    new NetworkLink("POL", "FRT", 2, 11, 35.0, "ACTIVE"),
                    new NetworkLink("FIR", "FRT", 2, 10, 35.0, "ACTIVE"),
                    new NetworkLink("FIR", "SHL", 3, 15, 25.0, "ACTIVE"),
                    new NetworkLink("AMB", "FRT", 2, 12, 30.0, "ACTIVE"),
                    new NetworkLink("FRT", "SHL", 2, 12, 24.0, "ACTIVE"),
                    new NetworkLink("AMB", "SHL", 5, 22, 20.0, "ACTIVE")
            ));
        }
    }

    private void seedSampleIncidents() {
        if (incidentRepository.count() == 0) {
            incidentRepository.saveAll(List.of(
                    new Incident(
                            "Simulated Sector-2 Flood Relay Alert",
                            "Simulated water-level sensor alert requiring coordination between Fire Station and Shelter.",
                            "CRITICAL",
                            "ACTIVE",
                            "Emergency Shelter",
                            adminEmail
                    ),
                    new Incident(
                            "Simulated VHF Repeater Battery Warning",
                            "Simulated backup generator test active at Field Response relay.",
                            "WARNING",
                            "ACTIVE",
                            "Field Response Team",
                            adminEmail
                    ),
                    new Incident(
                            "Simulated Ambulance Telemetry Check",
                            "Scheduled simulated telemetry verification completed without packet errors.",
                            "NORMAL",
                            "RESOLVED",
                            "Ambulance Unit",
                            adminEmail
                    )
            ));
        }
    }

    private void seedInitialSimulations() {
        if (metricRepository.count() == 0) {
            routingService.runDijkstra("ECC", "SHL", adminEmail, true);
            routingService.runDistanceVector("ECC", adminEmail, true);
            networkSimulationService.simulateTraffic("LOW", "ECC", "SHL", adminEmail);
            networkSimulationService.simulateTraffic("MEDIUM", "ECC", "SHL", adminEmail);
            networkSimulationService.simulateTraffic("HIGH", "ECC", "SHL", adminEmail);
            algorithmService.runCrc(new CrcRequest("1101011011", "10011", null), adminEmail);
            algorithmService.runGoBackN(new GoBackNRequest(8, 4, 4), adminEmail);
            algorithmService.runLeakyBucket(new LeakyBucketRequest(10, 4, List.of(5, 9, 7, 3, 12, 2)), adminEmail);
        }
    }
}
