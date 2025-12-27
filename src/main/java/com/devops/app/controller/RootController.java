package com.devops.app.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * Root controller providing basic application endpoints.
 *
 * DevOps Note: Spring Boot Actuator provides /actuator/health, /actuator/metrics, /actuator/prometheus
 * automatically. This controller adds custom endpoints for additional functionality.
 *
 * @RestController combines @Controller + @ResponseBody, meaning all methods return JSON by default.
 */
@RestController
public class RootController {

    // Inject application name from application.properties or use default
    // DevOps Note: Externalized configuration allows different values per environment (dev, staging, prod)
    @Value("${spring.application.name:devops-app}")
    private String appName;

    // Inject version from application.properties (set during CI/CD build)
    @Value("${app.version:1.0.0-SNAPSHOT}")
    private String appVersion;

    /**
     * Root endpoint - basic application info.
     *
     * DevOps Use Case: Quick verification that the service is responding.
     * Load balancers and ingress controllers often ping this endpoint.
     */
    @GetMapping("/")
    public Map<String, String> root() {
        Map<String, String> response = new HashMap<>();
        response.put("service", appName);
        response.put("status", "running");
        return response;
    }

    /**
     * Build/version information endpoint.
     *
     * DevOps Use Case: Verify which version is deployed in each environment.
     * CI/CD pipelines should inject build metadata (git commit, build number, timestamp).
     *
     * Note: Actuator's /actuator/info can also be configured for this via application.properties.
     */
    @GetMapping("/info")
    public Map<String, Object> info() {
        Map<String, Object> response = new HashMap<>();
        response.put("app", appName);
        response.put("version", appVersion);
        response.put("java", System.getProperty("java.version"));
        response.put("spring_boot", org.springframework.boot.SpringBootVersion.getVersion());

        // Environment info - useful for debugging which environment you're hitting
        response.put("environment", Map.of(
            "profile", System.getProperty("spring.profiles.active", "default"),
            "java_home", System.getenv("JAVA_HOME") != null ? System.getenv("JAVA_HOME") : "not_set"
        ));

        return response;
    }
}
