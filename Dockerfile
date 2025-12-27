# =============================================================================
# MULTI-STAGE DOCKERFILE FOR SPRING BOOT APPLICATION
# =============================================================================
# DevOps Note: Multi-stage builds separate build environment from runtime environment.
# Benefits:
# - Smaller final image (no Maven, no source code, just the JAR)
# - Better security (fewer tools = smaller attack surface)
# - Faster deployments (smaller images transfer faster)
# =============================================================================

# -----------------------------------------------------------------------------
# STAGE 1: BUILD
# -----------------------------------------------------------------------------
# Using Maven image with Eclipse Temurin JDK 17 (LTS)
# DevOps Note: eclipse-temurin is the official successor to AdoptOpenJDK
FROM maven:3.9-eclipse-temurin-17 AS builder

# Set working directory for build stage
WORKDIR /build

# Copy Maven configuration first (for layer caching)
# DevOps Note: Docker caches layers. By copying pom.xml first and running dependency
# download, we cache dependencies separately from source code changes.
# This means rebuilds only re-download dependencies if pom.xml changes.
COPY pom.xml .

# Download all dependencies (cached layer unless pom.xml changes)
# -B: Batch mode (non-interactive, good for CI)
# -DskipTests: Don't run tests during dependency resolution
# dependency:go-offline: Download all dependencies for offline build
RUN mvn dependency:go-offline -B

# Copy source code (this layer changes frequently)
COPY src ./src

# Build the application
# -DskipTests: Tests should run in CI pipeline, not during Docker build
# DevOps Note: For production, you might want to run tests here as a safety net
RUN mvn package -DskipTests -B

# -----------------------------------------------------------------------------
# STAGE 2: RUNTIME
# -----------------------------------------------------------------------------
# Using JRE-only image (smaller than JDK since we don't need compiler)
# DevOps Note: eclipse-temurin:17-jre-jammy is ~200MB vs ~400MB for full JDK
FROM eclipse-temurin:17-jre-jammy

# Labels for container metadata
# DevOps Note: These labels are queryable via `docker inspect` and useful for
# tracking image provenance in registries
LABEL maintainer="devops-team"
LABEL application="devops-app"
LABEL description="Spring Boot DevOps learning application"

# Create non-root user for security
# DevOps Note: Running containers as root is a security risk.
# Kubernetes PodSecurityPolicies often require non-root users.
RUN groupadd --gid 1000 appgroup && \
    useradd --uid 1000 --gid appgroup --shell /bin/bash --create-home appuser

# Set working directory
WORKDIR /app

# Copy the built JAR from builder stage
# DevOps Note: Only the JAR is copied, not Maven, source code, or build artifacts
COPY --from=builder /build/target/*.jar app.jar

# Change ownership to non-root user
RUN chown -R appuser:appgroup /app

# Switch to non-root user
USER appuser

# Expose the application port
# DevOps Note: This is documentation for the container. The actual port binding
# happens at runtime with `docker run -p 8080:8080` or Kubernetes containerPort.
EXPOSE 8080

# JVM configuration for containers
# DevOps Note: These settings optimize JVM for containerized environments:
# -XX:+UseContainerSupport: JVM respects container memory limits (default in JDK 11+)
# -XX:MaxRAMPercentage=75.0: Use 75% of container memory for heap (leave room for off-heap)
# -XX:+UseG1GC: G1 garbage collector, good for containers with varying heap sizes
# -Djava.security.egd: Faster startup by using non-blocking random source
ENV JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -XX:+UseG1GC -Djava.security.egd=file:/dev/./urandom"

# Health check for Docker (not Kubernetes - K8s has its own probes)
# DevOps Note: Docker Swarm and docker-compose use this. Kubernetes ignores it.
# --interval: Check every 30 seconds
# --timeout: Fail if check takes longer than 10 seconds
# --retries: Mark unhealthy after 3 consecutive failures
HEALTHCHECK --interval=30s --timeout=10s --retries=3 \
    CMD curl -f http://localhost:8080/actuator/health || exit 1

# Start the application
# Using shell form to allow JAVA_OPTS expansion
# DevOps Note: exec form (["java", ...]) doesn't expand variables.
# Shell form allows runtime JAVA_OPTS customization via: docker run -e JAVA_OPTS="..."
CMD exec java $JAVA_OPTS -jar app.jar
