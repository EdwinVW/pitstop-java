# 9. Architecture Decisions

Architecture decisions are recorded as Architecture Decision Records (ADRs) in the [adr](../adr/) folder.

| ADR | Title | Status | Summary |
|-----|-------|--------|---------|
| [0001](../adr/0001-microservices-architecture.md) | Microservices Architecture | Accepted | System is structured as microservices with independent services, per-service databases, and event-driven communication. Intentionally designed as a reference implementation despite the operational overhead being disproportionate to the functional scope. |
| [0002](../adr/0002-polyglot-design-per-microservice.md) | Polyglot Design per Microservice | Accepted | Each microservice is designed fit-for-purpose. Event Sourcing and DDD applied exclusively to WorkshopManagementAPI (core domain); Customer and Vehicle Management use simple CRUD. Different services warrant different design approaches. |
| [0003](../adr/0003-java-as-implementation-platform.md) | Java as Implementation Platform | Accepted | All services use Java 25 LTS, Spring Boot 4 and Maven, with one pom per service (no multi-module reactor). The messaging library is distributed via the `pitstop-java-sdk-base` image. Lombok, MapStruct, Spring AMQP, Spring Retry, Resilience4j, Thymeleaf Layout Dialect and Testcontainers are deliberately excluded. |
| [0004](../adr/0004-rabbitmq-as-message-broker.md) | RabbitMQ as Message Broker | Accepted | RabbitMQ is the asynchronous message broker. Push-based event notification with queue semantics; Kafka's strengths (long-term replay, persistent log) aren't needed since replay is handled at application level via the event store. |
| [0005](../adr/0005-time-service-for-time-progression.md) | Dedicated Time Service for Time Progression | Accepted | A dedicated TimeService publishes `DayHasPassed` events. All services subscribe to this rather than managing internal timers. Enables deterministic and testable time-dependent behaviour. |
| [0006](../adr/0006-no-api-gateway.md) | No API Gateway | Accepted | No API gateway or BFF layer. WebApp calls backend APIs directly via typed HTTP clients (Spring HTTP Interface clients). Keeps solution focused on core microservices patterns. |
| [0007](../adr/0007-postgresql-as-single-database-platform.md) | PostgreSQL as Single Database Platform | Accepted | All services use PostgreSQL. Avoids polyglot persistence complexity; keeps operational footprint and cognitive overhead minimal; runs natively on arm64 and x64. |
| [0008](../adr/0008-seq-for-centralized-logging.md) | Seq for Centralized Logging, via Logback and OTLP | Accepted | Seq as centralized log aggregation server. Logback + the OpenTelemetry Logback appender send structured logs via OTLP/HTTP to Seq's native ingestion endpoint, identified by `service.name`. Single-container deployment; demo-friendly web UI. |
| [0009](../adr/0009-infrastructure-messaging-abstraction.md) | Infrastructure Messaging Abstraction | Accepted | All messaging through the `MessagePublisher`/`MessageHandler` interfaces. No direct RabbitMQ client dependency in services. Enables broker portability and testability. |
| [0010](../adr/0010-message-wire-format.md) | camelCase JSON Wire Format for Messages | Accepted | Messages use camelCase JSON, named nested objects (`customerInfo`, `vehicleInfo`), `contentType=application/json` and no type information. The message type travels in the `MessageType` AMQP header. |

---
[← Back to arc42 index](arc42.md)
