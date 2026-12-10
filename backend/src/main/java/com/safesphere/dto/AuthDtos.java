package com.safesphere.dto;

import com.safesphere.model.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class AuthDtos {

    public record RegisterRequest(
            @NotBlank(message = "Full name is required")
            @Size(min = 2, max = 120, message = "Full name must be between 2 and 120 characters")
            String fullName,

            @NotBlank(message = "Email is required")
            @Email(message = "Invalid email format")
            String email,

            @NotBlank(message = "Phone number is required")
            @Size(min = 7, max = 30, message = "Invalid phone number")
            String phone,

            @NotBlank(message = "Password is required")
            @Size(min = 6, max = 100, message = "Password must be at least 6 characters")
            String password,

            @NotBlank(message = "Confirm password is required")
            String confirmPassword,

            @NotBlank(message = "Role is required")
            String role
    ) {}

    public record LoginRequest(
            @NotBlank(message = "Email is required")
            @Email(message = "Invalid email format")
            String email,

            @NotBlank(message = "Password is required")
            String password
    ) {}

    public record ProfileUpdateRequest(
            @NotBlank(message = "Full name is required")
            @Size(min = 2, max = 120, message = "Full name must be between 2 and 120 characters")
            String fullName,

            @NotBlank(message = "Phone number is required")
            @Size(min = 7, max = 30, message = "Invalid phone number")
            String phone,
            String alternateContactName,
            String alternateContactPhone
    ) {}

    public record UserResponse(
            Long id,
            String fullName,
            String email,
            String phone,
            Role role,
            boolean enabled,
            String alternateContactName,
            String alternateContactPhone
    ) {}

    public record UpdateRoleRequest(
            @NotBlank(message = "Role is required")
            String role
    ) {}

    public record UpdateStatusRequest(
            boolean enabled
    ) {}
}
