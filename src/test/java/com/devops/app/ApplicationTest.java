package com.devops.app;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests for the DevOps application.
 *
 * DevOps Note: These tests run during `mvn test` and in CI/CD pipelines.
 * They verify that endpoints respond correctly before deployment.
 *
 * @SpringBootTest starts the full application context with a random port.
 * This is slower than unit tests but validates real HTTP behavior.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApplicationTest {

    // Inject the random port assigned to the test server
    @LocalServerPort
    private int port;

    // TestRestTemplate for making HTTP requests in tests
    @Autowired
    private TestRestTemplate restTemplate;

    /**
     * Verify application context loads successfully.
     * DevOps Note: If this fails, the app won't start in production either.
     */
    @Test
    void contextLoads() {
        // If we get here without exception, context loaded successfully
        assertTrue(true);
    }

    /**
     * Test root endpoint returns service info.
     * DevOps Note: Basic smoke test to verify app is responding.
     */
    @Test
    void rootEndpointReturnsServiceInfo() {
        ResponseEntity<String> response = restTemplate.getForEntity(
            "http://localhost:" + port + "/",
            String.class
        );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().contains("devops-app"));
    }

    /**
     * Test Actuator readiness endpoint returns UP status.
     * DevOps Note: Kubernetes readiness probe uses this to determine if pod should receive traffic.
     * This endpoint includes our custom ApplicationReadinessIndicator checks.
     */
    @Test
    void actuatorReadinessEndpointReturnsUpStatus() {
        ResponseEntity<String> response = restTemplate.getForEntity(
            "http://localhost:" + port + "/actuator/health/readiness",
            String.class
        );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().contains("UP"));
    }

    /**
     * Test Actuator liveness endpoint returns UP status.
     * DevOps Note: Kubernetes liveness probe uses this. Separate from readiness.
     */
    @Test
    void actuatorLivenessEndpointReturnsUpStatus() {
        ResponseEntity<String> response = restTemplate.getForEntity(
            "http://localhost:" + port + "/actuator/health/liveness",
            String.class
        );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().contains("UP"));
    }

    /**
     * Test actuator health endpoint is accessible.
     * DevOps Note: Kubernetes liveness probe hits this endpoint.
     */
    @Test
    void actuatorHealthEndpointIsAccessible() {
        ResponseEntity<String> response = restTemplate.getForEntity(
            "http://localhost:" + port + "/actuator/health",
            String.class
        );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().contains("UP"));
    }

    /**
     * Test Prometheus metrics endpoint is accessible.
     * DevOps Note: Prometheus scrapes this endpoint for metrics.
     */
    @Test
    void prometheusEndpointIsAccessible() {
        ResponseEntity<String> response = restTemplate.getForEntity(
            "http://localhost:" + port + "/actuator/prometheus",
            String.class
        );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        // Prometheus format contains metric names with underscores
        assertTrue(response.getBody().contains("jvm_"));
    }
}
