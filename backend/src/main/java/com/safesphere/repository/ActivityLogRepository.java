package com.safesphere.repository;

import com.safesphere.model.ActivityLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ActivityLogRepository extends JpaRepository<ActivityLog, Long> {
    List<ActivityLog> findTop15ByOrderByCreatedAtDesc();
    List<ActivityLog> findTop15ByCategoryNotOrderByCreatedAtDesc(String category);
    List<ActivityLog> findTop15ByActorEmailIgnoreCaseAndCategoryNotOrderByCreatedAtDesc(String actorEmail, String category);
}
