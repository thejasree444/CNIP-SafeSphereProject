package com.safesphere.controller;

import com.safesphere.dto.AuthDtos.UpdateRoleRequest;
import com.safesphere.dto.AuthDtos.UpdateStatusRequest;
import com.safesphere.dto.AuthDtos.UserResponse;
import com.safesphere.model.Role;
import com.safesphere.model.User;
import com.safesphere.repository.UserRepository;
import com.safesphere.service.ActivityService;
import com.safesphere.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/users")
@PreAuthorize("hasRole('ADMINISTRATOR')")
public class UserController {

    private final UserRepository userRepository;
    private final AuthService authService;
    private final ActivityService activityService;

    public UserController(UserRepository userRepository, AuthService authService, ActivityService activityService) {
        this.userRepository = userRepository;
        this.authService = authService;
        this.activityService = activityService;
    }

    @GetMapping
    public List<UserResponse> listUsers() {
        return userRepository.findAll().stream()
                .map(authService::toResponse)
                .toList();
    }

    @PutMapping("/{id}/role")
    public ResponseEntity<UserResponse> updateRole(@PathVariable Long id,
                                                   @Valid @RequestBody UpdateRoleRequest req,
                                                   Authentication auth) {
        User target = userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        if (target.getEmail().equalsIgnoreCase(auth.getName())) {
            throw new IllegalArgumentException("Administrators cannot change their own role.");
        }
        Role newRole;
        try {
            newRole = Role.valueOf(req.role().trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid role specified.");
        }
        target.setRole(newRole);
        User saved = userRepository.save(target);
        activityService.logActivity("ADMIN", auth.getName(), "Updated role for " + saved.getEmail() + " to " + newRole.name() + ".");
        return ResponseEntity.ok(authService.toResponse(saved));
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<UserResponse> updateStatus(@PathVariable Long id,
                                                     @RequestBody UpdateStatusRequest req,
                                                     Authentication auth) {
        User target = userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        if (target.getEmail().equalsIgnoreCase(auth.getName())) {
            throw new IllegalArgumentException("Administrators cannot disable their own account.");
        }
        target.setEnabled(req.enabled());
        User saved = userRepository.save(target);
        activityService.logActivity("ADMIN", auth.getName(),
                (req.enabled() ? "Enabled" : "Disabled") + " account " + saved.getEmail() + ".");
        return ResponseEntity.ok(authService.toResponse(saved));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> deleteUser(@PathVariable Long id, Authentication auth) {
        User target = userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        if (target.getEmail().equalsIgnoreCase(auth.getName())) {
            throw new IllegalArgumentException("Administrators cannot delete their own account.");
        }
        userRepository.delete(target);
        activityService.logActivity("ADMIN", auth.getName(), "Deleted user account " + target.getEmail() + ".");
        return ResponseEntity.ok(Map.of("message", "User deleted"));
    }
}
