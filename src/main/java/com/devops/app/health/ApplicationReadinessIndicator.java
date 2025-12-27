package com.devops.app.health;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * Custom health indicator that integrates with Spring Boot Actuator.
 *
 * DevOps Note: This class automatically contributes to /actuator/health/readiness.
 * Spring discovers it via @Component and includes it in health checks.
 *
 * How it works:
 * 1. Spring calls health() method periodically
 * 2. If Health.up() → readiness probe passes
 * 3. If Health.down() → readiness probe fails → K8s removes pod from Service
 *
 * When to use:
 * - Application-specific readiness checks (cache warmed, config loaded, ML model ready)
 * - Checks that Spring doesn't provide out of the box
 * - Business logic that determines "ready for traffic"
 *
 * Built-in indicators (auto-added when dependencies present):
 * - DataSourceHealthIndicator (spring-boot-starter-jdbc)
 * - RedisHealthIndicator (spring-boot-starter-data-redis)
 * - MongoHealthIndicator (spring-boot-starter-data-mongodb)
 * - RabbitHealthIndicator (spring-boot-starter-amqp)
 * - KafkaHealthIndicator (spring-kafka)
 */
@Component
public class ApplicationReadinessIndicator implements HealthIndicator {

    // Simulate application state - in real apps, these would be injected services
    // DevOps Note: These flags demonstrate how to track async initialization tasks
    private volatile boolean cacheWarmed = true;      // TODO: Wire to real cache service
    private volatile boolean configLoaded = true;     // TODO: Wire to real config service
    private volatile boolean externalApiReachable = true; // TODO: Wire to real API client

    /**
     * Performs the health check.
     *
     * DevOps Note: This method should be FAST (< 100ms).
     * Slow health checks delay pod scheduling and can cause cascading failures.
     * If a check is slow, cache the result and check asynchronously.
     *
     * @return Health status with details
     */
    @Override
    public Health health() {
        Health.Builder builder = new Health.Builder();

        // Check 1: Is the cache warmed up?
        // DevOps Use Case: App needs pre-loaded data before handling requests
        // Example: Product catalog, feature flags, ML model weights
        if (!cacheWarmed) {
            return builder.down()
                .withDetail("cache", "warming up")
                .withDetail("message", "Cache not yet populated, cannot serve requests")
                .build();
        }

        // Check 2: Is configuration loaded?
        // DevOps Use Case: App fetches config from external source at startup
        // Example: Feature flags from LaunchDarkly, config from Consul/etcd
        if (!configLoaded) {
            return builder.down()
                .withDetail("config", "loading")
                .withDetail("message", "Configuration not yet loaded from remote source")
                .build();
        }

        // Check 3: Is critical external API reachable?
        // DevOps Use Case: App depends on external service to function
        // Example: Payment gateway, auth service, upstream API
        // Note: Be careful - if external API is flaky, your pods will churn
        if (!externalApiReachable) {
            return builder.down()
                .withDetail("externalApi", "unreachable")
                .withDetail("message", "Cannot reach required external API")
                .build();
        }

        // All checks passed - app is ready for traffic
        return builder.up()
            .withDetail("cache", "ready")
            .withDetail("config", "loaded")
            .withDetail("externalApi", "reachable")
            .build();
    }

    // =============================================================================
    // Methods to update readiness state (called by other services)
    // =============================================================================
    // DevOps Note: In a real app, these would be called by:
    // - Cache service after warming completes
    // - Config service after remote config is fetched
    // - Circuit breaker when external API state changes

    /**
     * Mark cache as warmed (ready) or not.
     * Call this from your cache warming service.
     */
    public void setCacheWarmed(boolean warmed) {
        this.cacheWarmed = warmed;
    }

    /**
     * Mark config as loaded or not.
     * Call this from your config loading service.
     */
    public void setConfigLoaded(boolean loaded) {
        this.configLoaded = loaded;
    }

    /**
     * Mark external API as reachable or not.
     * Call this from your circuit breaker or health check scheduler.
     */
    public void setExternalApiReachable(boolean reachable) {
        this.externalApiReachable = reachable;
    }
}
