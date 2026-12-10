package com.safesphere.repository;

import com.safesphere.model.OperatorNotification;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface OperatorNotificationRepository extends JpaRepository<OperatorNotification, Long> {
    List<OperatorNotification> findTop20ByRecipientEmailIgnoreCaseOrderByCreatedAtDesc(String email);
    long countByRecipientEmailIgnoreCaseAndReadFalse(String email);
    java.util.Optional<OperatorNotification> findByIdAndRecipientEmailIgnoreCase(Long id, String email);
}
