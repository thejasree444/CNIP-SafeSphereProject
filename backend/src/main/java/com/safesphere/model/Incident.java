package com.safesphere.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "incidents")
public class Incident {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 140)
    private String title;

    @Column(nullable = false, length = 500)
    private String description;

    @Column(nullable = false, length = 20)
    private String severity; // CRITICAL, WARNING, NORMAL

    @Column(nullable = false, length = 20)
    private String status; // ACTIVE, RESOLVED

    @Column(nullable = false, length = 120)
    private String locationNode;

    @Column(nullable = false, length = 160)
    private String createdBy;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    @Column(length = 32) private String incidentType;
    @Column(length = 300) private String address;
    @Column(length = 120) private String landmark;
    @Column(length = 120) private String locality;
    private Double latitude;
    private Double longitude;
    @Lob @Column(columnDefinition = "CLOB") private String photoDataUrl;
    @Column(length = 1000) private String resolutionFeedback;
    private Instant cancelledAt;

    public Incident() {}

    public Incident(String title, String description, String severity, String status, String locationNode, String createdBy) {
        this.title = title;
        this.description = description;
        this.severity = severity;
        this.status = status;
        this.locationNode = locationNode;
        this.createdBy = createdBy;
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getLocationNode() { return locationNode; }
    public void setLocationNode(String locationNode) { this.locationNode = locationNode; }

    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public String getIncidentType() { return incidentType == null ? "OTHER" : incidentType; }
    public void setIncidentType(String v) { incidentType = v; }
    public String getAddress() { return address; }
    public void setAddress(String v) { address = v; }
    public String getLandmark() { return landmark; }
    public void setLandmark(String v) { landmark = v; }
    public String getLocality() { return locality; }
    public void setLocality(String v) { locality = v; }
    public Double getLatitude() { return latitude; }
    public void setLatitude(Double v) { latitude = v; }
    public Double getLongitude() { return longitude; }
    public void setLongitude(Double v) { longitude = v; }
    public String getPhotoDataUrl() { return photoDataUrl; }
    public void setPhotoDataUrl(String v) { photoDataUrl = v; }
    public String getResolutionFeedback() { return resolutionFeedback; }
    public void setResolutionFeedback(String v) { resolutionFeedback = v; }
    public Instant getCancelledAt() { return cancelledAt; }
    public void setCancelledAt(Instant v) { cancelledAt = v; }
}
