package com.safesphere.repository;

import com.safesphere.model.TrafficSimulationMetric;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TrafficSimulationMetricRepository extends JpaRepository<TrafficSimulationMetric, Long> {
    Optional<TrafficSimulationMetric> findTopByTrafficLevelOrderByCreatedAtDesc(String trafficLevel);
    Optional<TrafficSimulationMetric> findTopByOrderByCreatedAtDesc();
}
