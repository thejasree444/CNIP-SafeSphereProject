package com.safesphere.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Files;
import java.nio.file.Path;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String frontendLocation = resolveFrontendLocation();
        registry.addResourceHandler("/**")
                .addResourceLocations(frontendLocation);
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/").setViewName("forward:/index.html");
    }

    private String resolveFrontendLocation() {
        Path parentFrontend = Path.of("..", "frontend").toAbsolutePath().normalize();
        if (Files.isDirectory(parentFrontend)) {
            return parentFrontend.toUri().toString();
        }
        Path localFrontend = Path.of("frontend").toAbsolutePath().normalize();
        return localFrontend.toUri().toString();
    }
}
