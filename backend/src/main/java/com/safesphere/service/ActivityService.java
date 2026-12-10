package com.safesphere.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.safesphere.model.ActivityLog;
import com.safesphere.model.SimulationRecord;
import com.safesphere.repository.ActivityLogRepository;
import com.safesphere.repository.SimulationRecordRepository;
import org.springframework.stereotype.Service;

@Service
public class ActivityService {

    private final ActivityLogRepository activityLogRepository;
    private final SimulationRecordRepository simulationRecordRepository;
    private final ObjectMapper objectMapper;

    public ActivityService(ActivityLogRepository activityLogRepository,
                           SimulationRecordRepository simulationRecordRepository,
                           ObjectMapper objectMapper) {
        this.activityLogRepository = activityLogRepository;
        this.simulationRecordRepository = simulationRecordRepository;
        this.objectMapper = objectMapper;
    }

    public void logActivity(String category, String actorEmail, String message) {
        activityLogRepository.save(new ActivityLog(category, actorEmail, message));
    }

    public void saveSimulation(String type, String actorEmail, String inputSummary, String resultSummary, Object detailsObj) {
        String json = "{}";
        if (detailsObj != null) {
            try {
                json = objectMapper.writeValueAsString(detailsObj);
            } catch (JsonProcessingException ignored) {
                json = "{}";
            }
        }
        simulationRecordRepository.save(new SimulationRecord(type, actorEmail, inputSummary, resultSummary, json));
    }

    public <T> T readLatestDetails(String simulationType, Class<T> targetClass) {
        return simulationRecordRepository.findTopBySimulationTypeOrderByCreatedAtDesc(simulationType)
                .map(rec -> {
                    try {
                        return objectMapper.readValue(rec.getDetailsJson(), targetClass);
                    } catch (Exception e) {
                        return null;
                    }
                })
                .orElse(null);
    }
}
