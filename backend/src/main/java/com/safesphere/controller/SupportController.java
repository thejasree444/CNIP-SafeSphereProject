package com.safesphere.controller;

import com.safesphere.service.ActivityService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/support")
public class SupportController {

    private final ActivityService activityService;

    public SupportController(ActivityService activityService) {
        this.activityService = activityService;
    }

    @PostMapping
    public ResponseEntity<Map<String, String>> submitQuestion(@Valid @RequestBody SupportQuestion request) {
        String message = request.message().trim().replaceAll("\\s+", " ");
        activityService.logActivity("SUPPORT", request.email().trim().toLowerCase(),
                "Help request from " + request.fullName().trim() + ": " + message);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("message", "Your question was sent to the SafeSphere support team."));
    }

    public record SupportQuestion(
            @NotBlank @Size(min = 2, max = 80) String fullName,
            @NotBlank @Email @Size(max = 160) String email,
            @NotBlank @Size(min = 10, max = 400) String message
    ) {}
}
