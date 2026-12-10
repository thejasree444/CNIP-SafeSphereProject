package com.safesphere.dto;

import com.safesphere.model.NetworkLink;
import com.safesphere.model.NetworkNode;
import jakarta.validation.constraints.NotBlank;

import java.util.List;

public class RoutingDtos {

    public record TopologyResponse(
            List<NetworkNode> nodes,
            List<NetworkLink> links
    ) {}

    public record DijkstraRequest(
            @NotBlank String sourceCode,
            @NotBlank String destinationCode
    ) {}

    public record DijkstraResult(
            String sourceCode,
            String destinationCode,
            boolean reachable,
            List<String> path,
            int totalCost,
            int estimatedLatencyMs,
            double bottleneckBandwidthMbps,
            boolean alternativeUsed,
            String message
    ) {}

    public record DvrRequest(
            @NotBlank String sourceCode
    ) {}

    public record DvrEntry(
            String destinationCode,
            String destinationName,
            String nextHopCode,
            int cost,
            List<String> path,
            boolean reachable
    ) {}

    public record DvrResult(
            String sourceCode,
            int iterations,
            List<DvrEntry> entries
    ) {}

    public record TrafficSimRequest(
            @NotBlank String trafficLevel,
            @NotBlank String sourceCode,
            @NotBlank String destinationCode
    ) {}

    public record TrafficSimResult(
            String trafficLevel,
            String routeSummary,
            List<String> path,
            int packetsSent,
            int packetsReceived,
            double packetLossPercent,
            double packetDeliveryRatio,
            double throughputMbps,
            double endToEndDelayMs
    ) {}

    public record RoutingSnapshotResponse(
            DijkstraResult dijkstra,
            DvrResult dvr,
            TrafficSimResult traffic
    ) {}
}
