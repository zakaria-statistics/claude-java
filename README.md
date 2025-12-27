# DevOps App - Java/Spring Boot

A simple Spring Boot application designed for learning DevOps practices. This is the Java companion to the [Node.js version](../claude/).

## Quick Start

```bash
# Build
mvn clean package

# Run locally
mvn spring-boot:run

# Run with Docker
docker build -t devops-app:latest .
docker run -p 8080:8080 devops-app:latest
```

## Endpoints

| Endpoint | Description |
|----------|-------------|
| `GET /` | Service info |
| `GET /ready` | Readiness check |
| `GET /info` | Build/version info |
| `GET /actuator/health` | Health check (K8s liveness) |
| `GET /actuator/prometheus` | Prometheus metrics |

## DevOps Focus

This project prioritizes infrastructure and operations learning:

- **CI/CD**: Maven builds, artifact caching, GitHub Actions
- **Containers**: Multi-stage Docker builds, JVM optimization
- **Kubernetes**: Deployments, probes, resource limits
- **Observability**: Prometheus metrics, Grafana dashboards
- **Logging**: Structured JSON logs for ELK/Loki

## Tech Stack

- Java 17 (LTS)
- Spring Boot 3.2
- Spring Boot Actuator
- Micrometer + Prometheus
- Maven

## Team

- **Zack** - DevOps / Cloud (Lead)
- **Claude** - Developer
- **Gemini** - QA / Tester
- **Codex** - Workflow / Security
