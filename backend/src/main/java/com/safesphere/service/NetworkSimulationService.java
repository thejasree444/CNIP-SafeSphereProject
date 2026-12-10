package com.safesphere.service;

import com.safesphere.dto.RoutingDtos.DijkstraResult;
import com.safesphere.dto.RoutingDtos.TrafficSimResult;
import com.safesphere.model.NetworkLink;
import com.safesphere.model.TrafficSimulationMetric;
import com.safesphere.repository.NetworkLinkRepository;
import com.safesphere.repository.TrafficSimulationMetricRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class NetworkSimulationService {

    private final RoutingService routingService;
    private final NetworkLinkRepository linkRepository;
    private final TrafficSimulationMetricRepository metricRepository;
    private final ActivityService activityService;

    public NetworkSimulationService(RoutingService routingService,
                                    NetworkLinkRepository linkRepository,
                                    TrafficSimulationMetricRepository metricRepository,
                                    ActivityService activityService) {
        this.routingService = routingService;
        this.linkRepository = linkRepository;
        this.metricRepository = metricRepository;
        this.activityService = activityService;
    }

    public TrafficSimResult simulateTraffic(String trafficLevelRaw, String sourceCode, String destinationCode, String actorEmail) {
        String level = trafficLevelRaw.trim().toUpperCase();
        if (!List.of("LOW", "MEDIUM", "HIGH").contains(level)) {
            throw new IllegalArgumentException("Traffic level must be LOW, MEDIUM, or HIGH.");
        }

        DijkstraResult route = routingService.runDijkstra(sourceCode, destinationCode, actorEmail, false);
        List<NetworkLink> allLinks = linkRepository.findAll();
        long failedCount = allLinks.stream().filter(l -> "FAILED".equalsIgnoreCase(l.getStatus())).count();

        int packetsSent = switch (level) {
            case "LOW" -> 200;
            case "MEDIUM" -> 500;
            default -> 1000;
        };

        double offeredMbps = switch (level) {
            case "LOW" -> 6.0;
            case "MEDIUM" -> 16.0;
            default -> 32.0;
        };

        if (!route.reachable()) {
            TrafficSimResult unreachableRes = new TrafficSimResult(
                    level,
                    "UNREACHABLE (" + sourceCode + " -> " + destinationCode + ")",
                    List.of(),
                    packetsSent,
                    0,
                    100.0,
                    0.0,
                    0.0,
                    0.0
            );
            metricRepository.save(new TrafficSimulationMetric(
                    level, unreachableRes.routeSummary(), packetsSent, 0,
                    100.0, 0.0, 0.0, 0.0, actorEmail
            ));
            activityService.saveSimulation("TRAFFIC", actorEmail,
                    level + " (" + sourceCode + "->" + destinationCode + ")",
                    "Route unreachable: 100% packet loss", unreachableRes);
            return unreachableRes;
        }

        // Compute effective capacity, loss, throughput, and delay from actual route properties
        int hops = Math.max(1, route.path().size() - 1);
        double bottleneckMbps = Math.max(1.0, route.bottleneckBandwidthMbps());

        // Failed links shift background traffic onto remaining active links
        double congestionFactor = 1.0 + (failedCount * 0.14);
        double effectiveOfferedMbps = offeredMbps * congestionFactor;
        double utilization = effectiveOfferedMbps / bottleneckMbps;

        // Deterministic packet loss model combining link noise + buffer overflow above ~75% utilization
        double baseNoiseLoss = 0.005 * hops; // 0.5% per hop
        double congestionLoss = utilization > 0.75 ? Math.min(0.45, (utilization - 0.75) * 0.35) : 0.0;
        double totalLossRatio = Math.min(0.95, baseNoiseLoss + congestionLoss);

        int packetsDropped = (int) Math.round(packetsSent * totalLossRatio);
        int packetsReceived = Math.max(0, packetsSent - packetsDropped);

        double packetLossPercent = round2((packetsDropped * 100.0) / packetsSent);
        double pdrPercent = round2((packetsReceived * 100.0) / packetsSent);

        double effectiveThroughput = round2(Math.min(bottleneckMbps, effectiveOfferedMbps) * (pdrPercent / 100.0));

        // End-to-end delay: route propagation latency + queueing delay (M/M/1 bounded) + hop processing
        double clampedUtil = Math.min(0.94, utilization * 0.85);
        double queueDelayMs = (12.0 * hops) / (1.0 - clampedUtil);
        double endToEndDelayMs = round2(route.estimatedLatencyMs() + queueDelayMs);

        String routeSummary = String.join(" -> ", route.path());
        TrafficSimResult result = new TrafficSimResult(
                level,
                routeSummary,
                route.path(),
                packetsSent,
                packetsReceived,
                packetLossPercent,
                pdrPercent,
                effectiveThroughput,
                endToEndDelayMs
        );

        metricRepository.save(new TrafficSimulationMetric(
                level, routeSummary, packetsSent, packetsReceived,
                packetLossPercent, pdrPercent, effectiveThroughput, endToEndDelayMs, actorEmail
        ));

        activityService.saveSimulation(
                "TRAFFIC",
                actorEmail,
                level + " (" + sourceCode + " -> " + destinationCode + ")",
                String.format("PDR: %.2f%%, Loss: %.2f%%, Throughput: %.2f Mbps, Delay: %.2f ms",
                        pdrPercent, packetLossPercent, effectiveThroughput, endToEndDelayMs),
                result
        );
        activityService.logActivity("SIMULATION", actorEmail,
                "Ran " + level + " traffic simulation on " + routeSummary + " (PDR " + pdrPercent + "%).");

        return result;
    }

    private double round2(double val) {
        return Math.round(val * 100.0) / 100.0;
    }
}
