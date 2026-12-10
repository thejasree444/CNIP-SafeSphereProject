package com.safesphere.model;

import jakarta.persistence.*;

@Entity
@Table(name = "network_links")
public class NetworkLink {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 16)
    private String sourceCode;

    @Column(nullable = false, length = 16)
    private String targetCode;

    @Column(nullable = false)
    private int cost;

    @Column(nullable = false)
    private int latencyMs;

    @Column(nullable = false)
    private double bandwidthMbps;

    @Column(nullable = false, length = 20)
    private String status = "ACTIVE";

    public NetworkLink() {}

    public NetworkLink(String sourceCode, String targetCode, int cost, int latencyMs, double bandwidthMbps, String status) {
        this.sourceCode = sourceCode;
        this.targetCode = targetCode;
        this.cost = cost;
        this.latencyMs = latencyMs;
        this.bandwidthMbps = bandwidthMbps;
        this.status = status;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getSourceCode() { return sourceCode; }
    public void setSourceCode(String sourceCode) { this.sourceCode = sourceCode; }

    public String getTargetCode() { return targetCode; }
    public void setTargetCode(String targetCode) { this.targetCode = targetCode; }

    public int getCost() { return cost; }
    public void setCost(int cost) { this.cost = cost; }

    public int getLatencyMs() { return latencyMs; }
    public void setLatencyMs(int latencyMs) { this.latencyMs = latencyMs; }

    public double getBandwidthMbps() { return bandwidthMbps; }
    public void setBandwidthMbps(double bandwidthMbps) { this.bandwidthMbps = bandwidthMbps; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
