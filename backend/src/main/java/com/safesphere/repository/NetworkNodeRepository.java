package com.safesphere.repository;

import com.safesphere.model.NetworkNode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface NetworkNodeRepository extends JpaRepository<NetworkNode, Long> {
    Optional<NetworkNode> findByCode(String code);
}
