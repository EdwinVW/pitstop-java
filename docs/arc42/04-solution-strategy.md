# 4. Solution Strategy

## 4.1 Technology Decisions

| Decision | Rationale |
|----------|-----------|
| **Microservices architecture** | Demonstrates decomposition, independent deployability, per-service data ownership, and eventual consistency. See [ADR-0001](../adr/0001-microservices-architecture.md). |
| **Java 25 / Spring Boot 4** | A single stack (Java, Spring Boot, Maven) keeps the solution accessible to Java developers. See [ADR-0003](../adr/0003-java-as-implementation-platform.md). |
| **RabbitMQ** | Push-based event notification with queue semantics; simpler than Kafka for the educational scope. See [ADR-0004](../adr/0004-rabbitmq-as-message-broker.md). |
| **PostgreSQL** | Single database platform avoids polyglot-persistence complexity, and runs natively on arm64 and x64. See [ADR-0007](../adr/0007-postgresql-as-single-database-platform.md). |
| **Docker** | Containerisation is the standard deployment model; Docker Compose runs the whole solution locally. |

## 4.2 Architectural Patterns & Approaches

| Pattern | Where Applied | Purpose |
|---------|---------------|---------|
| **Event-Driven Architecture** | All services | Services communicate asynchronously through domain events published to RabbitMQ. This decouples services and enables eventual consistency. |
| **Domain-Driven Design (DDD)** | WorkshopManagementAPI | The core bounded context uses Aggregates (`WorkshopPlanning`), value objects, and domain events to model complex business rules. |
| **Event Sourcing** | WorkshopManagementAPI | The `WorkshopPlanning` aggregate persists its state as a sequence of domain events in a dedicated event store, rather than as current-state snapshots. See [ADR-0002](../adr/0002-polyglot-design-per-microservice.md). |
| **CQRS** | WorkshopManagementAPI | Commands are transformed into events that modify the aggregate; a separate read-model is built by the WorkshopManagementEventHandler for query purposes. |
| **CRUD** | CustomerManagementAPI, VehicleManagementAPI | Supporting bounded contexts with simple lifecycle; Spring Data JPA with Flyway migrations. |
| **Messaging Abstraction** | infrastructure-messaging library | `MessagePublisher` and `MessageHandler` interfaces decouple all services from the concrete broker implementation. See [ADR-0009](../adr/0009-infrastructure-messaging-abstraction.md). |

## 4.3 Key Design Decisions

1. **Different design approaches per bounded context** — Workshop Management (core domain) uses DDD + event sourcing; Customer and Vehicle Management (supporting domains) use simple CRUD. This demonstrates that different services warrant different levels of design complexity.

2. **Dedicated Time Service** — Rather than using internal timers or cron jobs, a dedicated service publishes `DayHasPassed` events. This makes time-dependent behaviour fully deterministic and testable. See [ADR-0005](../adr/0005-time-service-for-time-progression.md).

3. **No API Gateway** — The WebApp calls backend APIs directly using Spring HTTP Interface clients (typed HTTP clients). This keeps the solution focused on core microservices patterns. See [ADR-0006](../adr/0006-no-api-gateway.md).

4. **Centralized logging with Seq** — All services use Logback (via SLF4J) for structured logging and send log events to a central Seq server through the OpenTelemetry Logback appender (OTLP). This provides a single pane of glass for observability. See [ADR-0008](../adr/0008-seq-for-centralized-logging.md).

5. **Read-model in Workshop Management** — The WorkshopManagementEventHandler builds a read-model with cached Customer and Vehicle data. This ensures Workshop Management can operate autonomously even when other services are offline.

---
[← Back to arc42 index](arc42.md)
