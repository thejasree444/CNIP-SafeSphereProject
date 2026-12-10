package com.safesphere.repository;

import com.safesphere.model.User;
import com.safesphere.model.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);
    java.util.List<User> findAllByRoleAndEnabledTrue(Role role);
}
