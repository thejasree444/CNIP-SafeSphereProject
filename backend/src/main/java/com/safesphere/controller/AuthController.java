package com.safesphere.controller;

import com.safesphere.dto.AuthDtos.LoginRequest;
import com.safesphere.dto.AuthDtos.ProfileUpdateRequest;
import com.safesphere.dto.AuthDtos.RegisterRequest;
import com.safesphere.dto.AuthDtos.UserResponse;
import com.safesphere.model.User;
import com.safesphere.repository.UserRepository;
import com.safesphere.service.ActivityService;
import com.safesphere.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final ActivityService activityService;

    public AuthController(AuthService authService,
                          AuthenticationManager authenticationManager,
                          UserRepository userRepository,
                          ActivityService activityService) {
        this.authService = authService;
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.activityService = activityService;
    }

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<UserResponse> login(@Valid @RequestBody LoginRequest request,
                                              HttpServletRequest httpRequest,
                                              HttpServletResponse httpResponse) {
        try {
            Authentication auth = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.email().trim().toLowerCase(), request.password())
            );
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(auth);
            SecurityContextHolder.setContext(context);

            HttpSession session = httpRequest.getSession(true);
            session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);

            User user = userRepository.findByEmailIgnoreCase(auth.getName())
                    .orElseThrow(() -> new IllegalStateException("Authenticated user not found"));
            activityService.logActivity("AUTH", user.getEmail(), "Signed in as " + user.getRole().name() + ".");
            return ResponseEntity.ok(authService.toResponse(user));
        } catch (DisabledException ex) {
            throw new IllegalArgumentException("This user account has been disabled by an Administrator.");
        } catch (BadCredentialsException ex) {
            throw new IllegalArgumentException("Invalid email or password.");
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout(HttpServletRequest request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            activityService.logActivity("AUTH", auth.getName(), "Signed out.");
        }
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
        return ResponseEntity.ok(Map.of("message", "Logged out successfully"));
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        User user = userRepository.findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new IllegalStateException("User not found"));
        return ResponseEntity.ok(authService.toResponse(user));
    }

    @PutMapping("/profile")
    public ResponseEntity<UserResponse> updateProfile(@Valid @RequestBody ProfileUpdateRequest request,
                                                      Authentication authentication) {
        User user = userRepository.findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new IllegalStateException("User not found"));
        user.setFullName(request.fullName().trim());
        user.setPhone(request.phone().trim());
        user.setAlternateContactName(request.alternateContactName() == null ? null : request.alternateContactName().trim());
        user.setAlternateContactPhone(request.alternateContactPhone() == null ? null : request.alternateContactPhone().trim());
        User saved = userRepository.save(user);
        activityService.logActivity("PROFILE", saved.getEmail(), "Updated profile details.");
        return ResponseEntity.ok(authService.toResponse(saved));
    }
}
