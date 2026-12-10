package com.safesphere.controller;

import com.safesphere.dto.RoutingDtos.TrafficSimRequest;
import com.safesphere.dto.RoutingDtos.TrafficSimResult;
import com.safesphere.model.SimulationRecord;
import com.safesphere.model.TrafficSimulationMetric;
import com.safesphere.repository.SimulationRecordRepository;
import com.safesphere.repository.TrafficSimulationMetricRepository;
import com.safesphere.service.NetworkSimulationService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class PerformanceController {

    private final NetworkSimulationService networkSimulationService;
    private final TrafficSimulationMetricRepository metricRepository;
    private final SimulationRecordRepository simulationRecordRepository;

    public PerformanceController(NetworkSimulationService networkSimulationService,
                                 TrafficSimulationMetricRepository metricRepository,
                                 SimulationRecordRepository simulationRecordRepository) {
        this.networkSimulationService = networkSimulationService;
        this.metricRepository = metricRepository;
        this.simulationRecordRepository = simulationRecordRepository;
    }

    @PostMapping("/simulations/traffic")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','OPERATOR')")
    public TrafficSimResult runTrafficSimulation(@Valid @RequestBody TrafficSimRequest req, Authentication auth) {
        return networkSimulationService.simulateTraffic(
                req.trafficLevel(),
                req.sourceCode().trim().toUpperCase(),
                req.destinationCode().trim().toUpperCase(),
                auth.getName()
        );
    }

    @PostMapping("/performance/benchmark")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','OPERATOR')")
    public Map<String, Object> runBenchmark(Authentication auth) {
        List<TrafficSimResult> results = List.of(
                networkSimulationService.simulateTraffic("LOW", "ECC", "SHL", auth.getName()),
                networkSimulationService.simulateTraffic("MEDIUM", "ECC", "SHL", auth.getName()),
                networkSimulationService.simulateTraffic("HIGH", "ECC", "SHL", auth.getName())
        );
        return Map.of("trafficComparisons", results);
    }

    @GetMapping("/performance/summary")
    public Map<String, Object> getPerformanceSummary() {
        List<TrafficSimulationMetric> comparisons = new ArrayList<>();
        for (String level : List.of("LOW", "MEDIUM", "HIGH")) {
            metricRepository.findTopByTrafficLevelOrderByCreatedAtDesc(level)
                    .ifPresent(comparisons::add);
        }
        List<SimulationRecord> history = simulationRecordRepository.findTop25ByOrderByCreatedAtDesc();
        return Map.of(
                "trafficComparisons", comparisons,
                "simulationHistory", history
        );
    }
}
