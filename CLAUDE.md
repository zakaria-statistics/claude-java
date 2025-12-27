# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Commands

```bash
# Build the project (compiles and packages JAR)
mvn clean package

# Run tests
mvn test

# Run the application locally (dev mode)
mvn spring-boot:run

# Run with specific profile
mvn spring-boot:run -Dspring-boot.run.profiles=dev

# Build Docker image
docker build -t devops-app:latest .

# Run Docker container
docker run -p 8080:8080 devops-app:latest

# Run with environment overrides
docker run -p 8080:8080 -e SERVER_PORT=8080 -e APP_VERSION=1.0.0 devops-app:latest
```

## Architecture

Spring Boot 3.x application with embedded Tomcat server. Uses Spring Boot Actuator for production-ready monitoring endpoints.

### Project Structure

```
src/main/java/com/devops/app/
├── Application.java           # Main entry point (@SpringBootApplication)
├── controller/
│   └── RootController.java    # Custom REST endpoints (/, /ready, /info)
src/main/resources/
└── application.properties     # Configuration (server, actuator, logging)
```

### Key Endpoints

| Endpoint | Source | Purpose |
|----------|--------|---------|
| `/` | RootController | Basic service info |
| `/ready` | RootController | Custom readiness check |
| `/info` | RootController | Build/version info |
| `/actuator/health` | Actuator | Kubernetes liveness probe |
| `/actuator/health/readiness` | Actuator | Kubernetes readiness probe |
| `/actuator/prometheus` | Actuator | Prometheus metrics scraping |
| `/actuator/metrics` | Actuator | Micrometer metrics JSON |

## DevOps & Cloud Focus

This project prioritizes DevOps/Cloud learning over application features. The app serves as a target for practicing the full DevOps lifecycle with Java/Spring Boot specifics.

### Java-Specific DevOps Considerations

- **Build Tools**: Maven (pom.xml) - understand dependency management, plugins, profiles
- **JVM Tuning**: Container memory settings, garbage collection, heap sizing
- **Multi-stage Builds**: Separate build (Maven+JDK) from runtime (JRE only)
- **Startup Time**: JVM warmup, consider GraalVM native-image for serverless

### Infrastructure Resources to Practice

- **Prometheus** - Scrape `/actuator/prometheus` endpoint
- **Grafana** - JVM dashboards (heap, GC, threads), HTTP request metrics
- **Docker** - Multi-stage builds, JVM container optimization
- **Kubernetes** - Deployments with resource limits, liveness/readiness probes
- **CI/CD** - Maven builds in GitHub Actions, artifact caching
- **Logging** - Structured JSON logs for ELK/Loki (configure in application.properties)

### Spring Boot Actuator Endpoints

Actuator provides production-ready endpoints out of the box:

```properties
# Exposed endpoints (configured in application.properties)
management.endpoints.web.exposure.include=health,info,prometheus,metrics
```

### JVM Container Configuration

```dockerfile
# Recommended JVM flags for containers (in Dockerfile)
-XX:+UseContainerSupport      # Respect container memory limits
-XX:MaxRAMPercentage=75.0     # Use 75% of container RAM for heap
-XX:+UseG1GC                  # G1 garbage collector
```

## Coding Rules

**Always add comments to explain configurations**, including:
- Maven dependencies (what they provide, why needed)
- Spring annotations (@RestController, @Value, @GetMapping - explain purpose)
- application.properties entries (what they control, DevOps implications)
- Dockerfile instructions (why each step, layer caching, security)
- JVM flags (what they optimize, container implications)

This project is for learning DevOps - clarity over brevity.

## Team Collaboration

- **Zack** - DevOps / Cloud (Lead)
- **Claude** - Developer
- **Gemini** - QA / Tester
- **Codex** - Workflow / Security

**Sync files location:** Check `~/teams/claude/agents-sync/` for team notes (shared with Node.js project)

## Related Projects

- `~/teams/claude/` - Node.js version (reference implementation)
- This project focuses on Java-specific DevOps patterns while sharing the same infrastructure goals
