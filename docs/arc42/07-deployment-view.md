# 7. Deployment View

## 7.1 Docker Compose (Local Development)

The primary deployment model is Docker Compose. All services and infrastructure are defined in `src/docker-compose.yml` (Compose project name `pitstop-java`).

![Deployment View](img/07-deployment.png)

*Diagram source: [diagrams/07-deployment.puml](diagrams/07-deployment.puml)*

### Container Images

| Container | Image | Ports (host:container) |
|-----------|-------|----------------------|
| rabbitmq | `rabbitmq:3-management-alpine` | 15672:15672 (management UI), 5672:5672 (AMQP) |
| sqlserver | `mcr.microsoft.com/mssql/server:2022-latest` | 1434:1433 |
| mailserver | `maildev/maildev:1.1.0` | 25:25 (SMTP), 4000:80 (web UI) |
| logserver | `datalust/seq:latest` | 5341:80 |
| vehiclemanagementapi | `pitstop-java/vehiclemanagementapi:1.0` | 5000 (dynamic) |
| customermanagementapi | `pitstop-java/customermanagementapi:1.0` | 5100 (dynamic) |
| workshopmanagementapi | `pitstop-java/workshopmanagementapi:1.0` | 5200 (dynamic) |
| auditlogservice | `pitstop-java/auditlogservice:1.0` | — |
| invoiceservice | `pitstop-java/invoiceservice:1.0` | — |
| notificationservice | `pitstop-java/notificationservice:1.0` | — |
| timeservice | `pitstop-java/timeservice:1.0` | — |
| workshopmanagementeventhandler | `pitstop-java/workshopmanagementeventhandler:1.0` | — |
| webapp | `pitstop-java/webapp:1.0` | 7005:7005 |

### Data Volumes

SQL Server, RabbitMQ, and other stateful services mount volumes under `src/.containerdata/` (next to `docker-compose.yml`, git-ignored) for data persistence across restarts.

## 7.2 Docker Image Build

All services use multi-stage Docker builds on two shared base images (built by `scripts/rebuild-all-docker-images.sh` from the `docker/` folder):

1. **SDK image** (`pitstop-java-sdk-base:1.0`, `docker/java-sdk-base.Dockerfile`) — JDK 25 + Maven 3.9, with the shared `infrastructure-messaging` library installed in its local Maven repository. Used for building the application (`mvn package -DskipTests`).
2. **Runtime image** (`pitstop-java-runtime-base:1.0`, `docker/java-runtime-base.Dockerfile`) — Eclipse Temurin 25 JRE + `curl`, running as a non-root user. Runs the application with `java -jar`.
   - There is only one runtime image: the embedded web server (Tomcat) is part of the application jar, so APIs, the WebApp and background services all use the same JRE image.
   - The WebApp adds a Node.js + pnpm stage that builds the front-end assets with Vite before the Maven stage.

The Dockerfiles of the HTTP services (APIs and WebApp) include a `HEALTHCHECK` statement that periodically calls the service's `/hc` endpoint. The runtime image ships `curl` for this purpose.

---
[← Back to arc42 index](arc42.md)
