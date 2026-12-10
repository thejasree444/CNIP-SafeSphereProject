package com.safesphere.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "simulation_records")
public class SimulationRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 40)
    private String simulationType; // DIJKSTRA, DVR, TRAFFIC, CRC, GO_BACK_N, LEAKY_BUCKET

    @Column(nullable = false, length = 160)
    private String executedBy;

    @Column(nullable = false, length = 300)
    private String inputSummary;

    @Column(nullable = false, length = 500)
    private String resultSummary;

    @Lob
    @Column(columnDefinition = "CLOB")
    private String detailsJson;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    public SimulationRecord() {}

    public SimulationRecord(String simulationType, String executedBy, String inputSummary, String resultSummary, String detailsJson) {
        this.simulationType = simulationType;
        this.executedBy = executedBy;
        this.inputSummary = inputSummary;
        this.resultSummary = resultSummary;
        this.detailsJson = detailsJson;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getSimulationType() { return simulationType; }
    public void setSimulationType(String simulationType) { this.simulationType = simulationType; }

    public String getExecutedBy() { return executedBy; }
    public void setExecutedBy(String executedBy) { this.executedBy = executedBy; }

    public String getInputSummary() { return inputSummary; }
    public void setInputSummary(String inputSummary) { this.inputSummary = inputSummary; }

    public String getResultSummary() { return resultSummary; }
    public void setResultSummary(String resultSummary) { this.resultSummary = resultSummary; }

    public String getDetailsJson() { return detailsJson; }
    public void setDetailsJson(String detailsJson) { this.detailsJson = detailsJson; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
