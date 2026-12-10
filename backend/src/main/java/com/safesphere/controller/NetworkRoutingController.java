package com.safesphere.controller;

import com.safesphere.dto.RoutingDtos.*;
import com.safesphere.model.NetworkLink;
import com.safesphere.repository.NetworkLinkRepository;
import com.safesphere.repository.NetworkNodeRepository;
import com.safesphere.service.ActivityService;
import com.safesphere.service.RoutingService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class NetworkRoutingController {

    private final NetworkNodeRepository nodeRepository;
    private final NetworkLinkRepository linkRepository;
    private final RoutingService routingService;
    private final ActivityService activityService;

    public NetworkRoutingController(NetworkNodeRepository nodeRepository,
                                    NetworkLinkRepository linkRepository,
                                    RoutingService routingService,
                                    ActivityService activityService) {
        this.nodeRepository = nodeRepository;
        this.linkRepository = linkRepository;
        this.routingService = routingService;
        this.activityService = activityService;
    }

    @GetMapping("/network/topology")
    public TopologyResponse getTopology() {
        return new TopologyResponse(nodeRepository.findAll(), linkRepository.findAll());
    }

    @PostMapping("/network/links/{id}/fail")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','OPERATOR')")
    public TopologyResponse failLink(@PathVariable Long id, Authentication auth) {
        NetworkLink link = linkRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Link not found"));
        link.setStatus("FAILED");
        linkRepository.save(link);
        activityService.logActivity("NETWORK", auth.getName(),
                "Simulated link failure on " + link.getSourceCode() + " <-> " + link.getTargetCode() + ".");
        return getTopology();
    }

    @PostMapping("/network/links/{id}/restore")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','OPERATOR')")
    public TopologyResponse restoreLink(@PathVariable Long id, Authentication auth) {
        NetworkLink link = linkRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Link not found"));
        link.setStatus("ACTIVE");
        linkRepository.save(link);
        activityService.logActivity("NETWORK", auth.getName(),
                "Restored link " + link.getSourceCode() + " <-> " + link.getTargetCode() + ".");
        return getTopology();
    }

    @PostMapping("/network/links/restore-all")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','OPERATOR')")
    public TopologyResponse restoreAllLinks(Authentication auth) {
        List<NetworkLink> links = linkRepository.findAll();
        links.forEach(l -> l.setStatus("ACTIVE"));
        linkRepository.saveAll(links);
        activityService.logActivity("NETWORK", auth.getName(), "Restored all network communication links.");
        return getTopology();
    }

    @PostMapping("/routing/dijkstra")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','OPERATOR')")
    public DijkstraResult runDijkstra(@Valid @RequestBody DijkstraRequest req, Authentication auth) {
        return routingService.runDijkstra(req.sourceCode().trim().toUpperCase(),
                req.destinationCode().trim().toUpperCase(), auth.getName(), true);
    }

    @PostMapping("/routing/dvr")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','OPERATOR')")
    public DvrResult runDvr(@Valid @RequestBody DvrRequest req, Authentication auth) {
        return routingService.runDistanceVector(req.sourceCode().trim().toUpperCase(), auth.getName(), true);
    }

    @GetMapping("/routing/latest")
    public RoutingSnapshotResponse getLatestRoutingSnapshot() {
        DijkstraResult dijkstra = activityService.readLatestDetails("DIJKSTRA", DijkstraResult.class);
        DvrResult dvr = activityService.readLatestDetails("DVR", DvrResult.class);
        TrafficSimResult traffic = activityService.readLatestDetails("TRAFFIC", TrafficSimResult.class);
        return new RoutingSnapshotResponse(dijkstra, dvr, traffic);
    }
}
