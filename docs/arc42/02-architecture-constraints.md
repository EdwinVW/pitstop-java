# 2. Architecture Constraints

## 2.1 Technical Constraints

| Constraint | Description |
|------------|-------------|
| **Java 25 / Spring Boot 4** | All services are implemented in Java 25 (LTS) with Spring Boot 4 and built with Maven (one `pom.xml` per service). The shared messaging library is distributed as a Maven artifact through the `pitstop-java-sdk-base` Docker image. See [ADR-0003](../adr/0003-java-as-implementation-platform.md). |
| **Docker** | Every service and all infrastructure components run as Linux Docker containers. Docker Compose is the primary local orchestration tool. |
| **PostgreSQL** | A single PostgreSQL server is used as the database platform for all services. It must run natively on arm64 (Apple Silicon) and x64. This is a deliberate simplification; production deployments would use separate servers. See [ADR-0007](../adr/0007-postgresql-as-single-database-platform.md). |
| **RabbitMQ** | RabbitMQ is the sole message broker for all asynchronous inter-service communication. See [ADR-0004](../adr/0004-rabbitmq-as-message-broker.md). |
| **Message wire format** | All messages (events and HTTP commands) use camelCase JSON with named nested objects. Every service must read and write this format. See [ADR-0010](../adr/0010-message-wire-format.md). |

## 2.2 Organisational Constraints

| Constraint | Description |
|------------|-------------|
| **Educational purpose** | The solution is a reference implementation for conference talks and workshops. Architectural decisions prioritise demonstrability and clarity over production readiness. |
| **Single developer** | The project is maintained by a single developer, which limits the breadth of technology choices and favours simplicity. |
| **Open source** | The code is publicly available on GitHub. No proprietary dependencies or licences are used (except Seq, which has a free tier for development). |

## 2.3 Conventions

| Convention | Description |
|------------|-------------|
| **Per-service database** | Each service owns its data and accesses it through its own database schema. No shared databases between services (one database per service on a single PostgreSQL server). |
| **Asynchronous communication** | Services communicate exclusively through events via RabbitMQ. There are no synchronous service-to-service calls (only the WebApp calls APIs synchronously). |
| **infrastructure-messaging abstraction** | All message-broker interaction goes through the `MessagePublisher` / `MessageHandler` interfaces of the `nl.pitstop:pitstop-infrastructure-messaging` library. No service directly depends on `com.rabbitmq:amqp-client`. See [ADR-0009](../adr/0009-infrastructure-messaging-abstraction.md). |
| **Coding conventions** | Naming, project layout, configuration and testing conventions for the Java code are described in [conventions.md](../conventions.md). |

---
[← Back to arc42 index](arc42.md)
