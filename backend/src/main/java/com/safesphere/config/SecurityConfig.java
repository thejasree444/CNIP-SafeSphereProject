package com.safesphere.config;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authConfig) throws Exception {
        return authConfig.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
            .authorizeHttpRequests(auth -> auth
                // Public frontend pages and assets
                .requestMatchers(
                    "/", "/index.html", "/login.html", "/register.html",
                    "/dashboard-main.html", "/dashboard-citizen.html", "/dashboard-routing.html",
                    "/dashboard-error-congestion.html", "/dashboard-performance.html",
                    "/css/**", "/js/**", "/favicon.ico"
                ).permitAll()
                // Public authentication endpoints
                .requestMatchers("/api/auth/register", "/api/auth/login", "/api/auth/logout", "/api/support").permitAll()
                // Admin-only user management
                .requestMatchers("/api/users/**").hasRole("ADMINISTRATOR")
                // Write / simulation operations allowed only for Administrator and Operator
                .requestMatchers(HttpMethod.POST, "/api/incidents").hasAnyRole("ADMINISTRATOR", "OPERATOR", "VIEWER")
                .requestMatchers(HttpMethod.POST, "/api/incidents/*/resolve").hasAnyRole("ADMINISTRATOR", "OPERATOR")
                .requestMatchers(HttpMethod.PUT, "/api/incidents/*/citizen-location", "/api/incidents/*/feedback").hasRole("VIEWER")
                .requestMatchers(HttpMethod.POST, "/api/network/**", "/api/routing/**", "/api/simulations/**", "/api/algorithms/**", "/api/performance/**").hasAnyRole("ADMINISTRATOR", "OPERATOR")
                .requestMatchers(HttpMethod.PUT, "/api/incidents/**").hasAnyRole("ADMINISTRATOR", "OPERATOR")
                // All other API endpoints require an authenticated account
                .requestMatchers("/api/**").authenticated()
                .anyRequest().permitAll()
            )
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((req, res, authEx) -> {
                    res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    res.setContentType("application/json");
                    res.getWriter().write("{\"message\":\"Authentication required. Please sign in.\"}");
                })
                .accessDeniedHandler((req, res, accessEx) -> {
                    res.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    res.setContentType("application/json");
                    res.getWriter().write("{\"message\":\"Access denied. Your role does not have permission for this action.\"}");
                })
            )
            .formLogin(form -> form.disable())
            .httpBasic(basic -> basic.disable());

        return http.build();
    }
}
