package com.safesphere.service;

import com.safesphere.dto.AuthDtos.RegisterRequest;
import com.safesphere.dto.AuthDtos.UserResponse;
import com.safesphere.model.Role;
import com.safesphere.model.User;
import com.safesphere.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final ActivityService activityService;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       ActivityService activityService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.activityService = activityService;
    }

    public UserResponse register(RegisterRequest req) {
        if (!req.password().equals(req.confirmPassword())) {
            throw new IllegalArgumentException("Password and Confirm Password must match.");
        }

        String requestedRole = req.role().trim().toUpperCase();
        Role role;
        try {
            role = Role.valueOf(requestedRole);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid role selected. Choose ADMINISTRATOR, OPERATOR, or VIEWER.");
        }

        String normalizedEmail = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new IllegalArgumentException("An account with this email already exists.");
        }

        User user = new User(
                req.fullName().trim(),
                normalizedEmail,
                req.phone().trim(),
                passwordEncoder.encode(req.password()),
                role
        );
        User saved = userRepository.save(user);
        activityService.logActivity("AUTH", saved.getEmail(), "Registered new " + role.name() + " account.");
        return toResponse(saved);
    }

    public UserResponse toResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getRole(),
                user.isEnabled(),
                user.getAlternateContactName(),
                user.getAlternateContactPhone()
        );
    }
}
