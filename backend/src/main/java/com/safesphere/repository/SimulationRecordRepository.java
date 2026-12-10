package com.safesphere.repository;

import com.safesphere.model.SimulationRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SimulationRecordRepository extends JpaRepository<SimulationRecord, Long> {
    List<SimulationRecord> findTop25ByOrderByCreatedAtDesc();
    Optional<SimulationRecord> findTopBySimulationTypeOrderByCreatedAtDesc(String simulationType);
}
