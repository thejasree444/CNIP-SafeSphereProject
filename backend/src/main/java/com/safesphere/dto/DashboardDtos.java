package com.safesphere.dto;

import com.safesphere.model.ActivityLog;
import com.safesphere.model.Incident;
import com.safesphere.model.NetworkLink;
import com.safesphere.model.NetworkNode;
import jakarta.validation.constraints.NotBlank;

import java.util.List;

public class DashboardDtos {

    public record IncidentRequest(
            @NotBlank(message = "Title is required") String title,
            @NotBlank(message = "Description is required") String description,
            @NotBlank(message = "Severity is required") String severity,
            @NotBlank(message = "Status is required") String status,
            @NotBlank(message = "Location node is required") String locationNode,
            String incidentType, String address, String landmark, String locality,
            Double latitude, Double longitude, String photoDataUrl
    ) {}

    public record DashboardSummaryResponse(
            long totalNodes,
            long activeLinks,
            long failedLinks,
            long totalIncidents,
            long activeIncidents,
            long resolvedIncidents,
            String networkStatus,
            List<NetworkNode> nodes,
            List<NetworkLink> links,
            List<Incident> incidents,
            List<ActivityLog> recentActivities
    ) {}
}
