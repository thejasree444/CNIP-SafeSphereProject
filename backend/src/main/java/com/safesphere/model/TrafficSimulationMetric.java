package com.safesphere.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "traffic_simulation_metrics")
public class TrafficSimulationMetric {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 20)
    private String trafficLevel; // LOW, MEDIUM, HIGH

    @Column(nullable = false, length = 200)
    private String routeSummary;

    private int packetsSent;
    private int packetsReceived;
    private double packetLossPercent;
    private double packetDeliveryRatio;
    private double throughputMbps;
    private double endToEndDelayMs;

    @Column(nullable = false, length = 160)
    private String executedBy;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    public TrafficSimulationMetric() {}

    public TrafficSimulationMetric(String trafficLevel, String routeSummary, int packetsSent, int packetsReceived,
                                   double packetLossPercent, double packetDeliveryRatio, double throughputMbps,
                                   double endToEndDelayMs, String executedBy) {
        this.trafficLevel = trafficLevel;
        this.routeSummary = routeSummary;
        this.packetsSent = packetsSent;
        this.packetsReceived = packetsReceived;
        this.packetLossPercent = packetLossPercent;
        this.packetDeliveryRatio = packetDeliveryRatio;
        this.throughputMbps = throughputMbps;
        this.endToEndDelayMs = endToEndDelayMs;
        this.executedBy = executedBy;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTrafficLevel() { return trafficLevel; }
    public void setTrafficLevel(String trafficLevel) { this.trafficLevel = trafficLevel; }

    public String getRouteSummary() { return routeSummary; }
    public void setRouteSummary(String routeSummary) { this.routeSummary = routeSummary; }

    public int getPacketsSent() { return packetsSent; }
    public void setPacketsSent(int packetsSent) { this.packetsSent = packetsSent; }

    public int getPacketsReceived() { return packetsReceived; }
    public void setPacketsReceived(int packetsReceived) { this.packetsReceived = packetsReceived; }

    public double getPacketLossPercent() { return packetLossPercent; }
    public void setPacketLossPercent(double packetLossPercent) { this.packetLossPercent = packetLossPercent; }

    public double getPacketDeliveryRatio() { return packetDeliveryRatio; }
    public void setPacketDeliveryRatio(double packetDeliveryRatio) { this.packetDeliveryRatio = packetDeliveryRatio; }

    public double getThroughputMbps() { return throughputMbps; }
    public void setThroughputMbps(double throughputMbps) { this.throughputMbps = throughputMbps; }

    public double getEndToEndDelayMs() { return endToEndDelayMs; }
    public void setEndToEndDelayMs(double endToEndDelayMs) { this.endToEndDelayMs = endToEndDelayMs; }

    public String getExecutedBy() { return executedBy; }
    public void setExecutedBy(String executedBy) { this.executedBy = executedBy; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
