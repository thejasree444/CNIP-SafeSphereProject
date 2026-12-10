package com.safesphere.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "operator_notifications")
public class OperatorNotification {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 160)
    private String recipientEmail;
    @Column(nullable = false, length = 140)
    private String incidentTitle;
    @Column(nullable = false, length = 500)
    private String message;
    @Column(nullable = false)
    private Instant createdAt = Instant.now();
    @Column(nullable = false)
    private boolean read;
    @Column(length = 24) private String notificationType = "INCIDENT";
    private Long incidentId;

    public OperatorNotification() {}
    public OperatorNotification(String recipientEmail, String incidentTitle, String message) {
        this.recipientEmail = recipientEmail;
        this.incidentTitle = incidentTitle;
        this.message = message;
    }
    public Long getId() { return id; }
    public String getRecipientEmail() { return recipientEmail; }
    public String getIncidentTitle() { return incidentTitle; }
    public String getMessage() { return message; }
    public Instant getCreatedAt() { return createdAt; }
    public boolean isRead() { return read; }
    public void setRead(boolean read) { this.read = read; }
    public String getNotificationType() { return notificationType; }
    public void setNotificationType(String v) { notificationType = v; }
    public Long getIncidentId() { return incidentId; }
    public void setIncidentId(Long v) { incidentId = v; }
}
