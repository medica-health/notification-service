package com.cdac.notification.common;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * {@code GET /} and {@code GET /api/health}, the same on every service (SRS 5.3).
 * Kubernetes probes use {@code /actuator/health/liveness|readiness} instead, because those
 * don't wait on dependencies.
 */
@RestController
public class HealthController {

    private final String environment;
    private final DependencyStatusService dependencies;

    public HealthController(@Value("${spring.profiles.active:development}") String environment,
                            DependencyStatusService dependencies) {
        this.environment = environment;
        this.dependencies = dependencies;
    }

    @GetMapping("/")
    public Map<String, String> root() {
        return Map.of("message", "Running");
    }

    @GetMapping("/api/health")
    public ApiResponse<Map<String, Object>> health() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("service", "notification-service");
        data.put("environment", environment);
        data.put("dependencies", dependencies.status());
        return ApiResponse.ok("API is running successfully", data);
    }
}
