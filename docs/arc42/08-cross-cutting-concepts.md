# 8. Cross-cutting Concepts

## 8.1 Messaging and Event-Driven Communication

All inter-service communication is asynchronous and event-driven via RabbitMQ:

- **Publishing**: Services use `MessagePublisher.publishMessage(messageType, message, routingKey)` to publish domain events.
- **Consuming**: Background services implement `MessageHandlerCallback.handleMessage(messageType, body)` and register with `MessageHandler.start(callback)`.
- **Exchange type**: Fanout — every subscribed queue receives every message. All services use the single exchange `Pitstop` with routing key `""`; the message type travels in the `MessageType` AMQP header.
- **Wire format**: JSON in camelCase, `contentType=application/json`, UTF-8. The message contract (fields and sample messages) is documented in `src/contracts/message-catalog.md`. See [ADR-0010](../adr/0010-message-wire-format.md).
- **Reliability**: Manual message acknowledgement (no auto-ack). A message is acknowledged when the callback returns `true`. Note that the workers return `true` even when handling fails (they log the error), so failed messages are not redelivered (known issues Q13/Q14 in the [known-issues backlog](../quirks-backlog.md)).
- **Retry**: The initial connection to RabbitMQ is retried (up to 9 retries, 5 seconds apart) for both publishing and consuming. Publishing a message itself is not retried.
- **Abstraction**: The `infrastructure-messaging` library decouples services from the concrete broker. See [ADR-0009](../adr/0009-infrastructure-messaging-abstraction.md).

### Domain Events

| Event | Published by | Consumed by |
|-------|-------------|-------------|
| `CustomerRegistered` | CustomerManagementAPI | WorkshopMgmtEventHandler, NotificationService, InvoiceService, AuditlogService |
| `VehicleRegistered` | VehicleManagementAPI | WorkshopMgmtEventHandler, AuditlogService |
| `WorkshopPlanningCreated` | WorkshopManagementAPI | AuditlogService (the WorkshopMgmtEventHandler receives it, but ignores it) |
| `MaintenanceJobPlanned` | WorkshopManagementAPI | WorkshopMgmtEventHandler, NotificationService, InvoiceService, AuditlogService |
| `MaintenanceJobFinished` | WorkshopManagementAPI | WorkshopMgmtEventHandler, NotificationService, InvoiceService, AuditlogService |
| `DayHasPassed` | TimeService | NotificationService, InvoiceService, AuditlogService |

> Because the exchange is a fanout exchange, every queue receives every event. Services ignore (and acknowledge) the events they do not handle.

## 8.2 Persistence

### Database-per-service

Each service has its own logical database on the shared SQL Server instance:

| Service | Database | ORM / Data Access |
|---------|----------|-------------------|
| CustomerManagementAPI | `CustomerManagement` | Spring Data JPA (Flyway migrations on startup) |
| VehicleManagementAPI | `VehicleManagement` | Spring Data JPA (Flyway migrations on startup) |
| WorkshopManagementAPI | `WorkshopManagementEventStore` | Spring `JdbcClient` (event store) |
| WorkshopManagementAPI / EventHandler | `WorkshopManagement` | Spring `JdbcClient` in the API (reference data, read-only); Spring Data JPA + Flyway in the EventHandler (read-model) |
| NotificationService | `Notification` | Spring `JdbcClient` |
| InvoiceService | `Invoicing` | Spring `JdbcClient` |
| AuditlogService | — (text files, no database) | — |

The split between JPA (CRUD services and the read-model) and plain SQL with `JdbcClient` (event store and the worker services) follows the fit-for-purpose design per service, see [ADR-0002](../adr/0002-polyglot-design-per-microservice.md) and [ADR-0003](../adr/0003-java-as-implementation-platform.md).

### Automatic Database Creation

All databases are automatically created on first startup. For the JPA services, the database is created (on `master`) before Flyway runs its migrations; the `JdbcClient` services create their database and tables in code. Both retry while SQL Server is not yet available. The event-store database (`WorkshopManagementEventStore`) is created by the WorkshopManagementAPI.

## 8.3 Logging and Observability

- **Framework**: [Logback](https://logback.qos.ch/) (the Spring Boot default) through the SLF4J API, with structured logging: structured properties are added with the SLF4J fluent API (`addKeyValue`).
- **Sinks**: Console and Seq server. Seq is reached through the [OpenTelemetry Logback appender](https://github.com/open-telemetry/opentelemetry-java-instrumentation/tree/main/instrumentation/logback/logback-appender-1.0/library), which sends the log records via OTLP/HTTP to Seq's native ingestion endpoint (`/ingest/otlp/v1/logs`). See [ADR-0008](../adr/0008-seq-for-centralized-logging.md).
- **Enrichment**: The service name is sent as the OpenTelemetry resource attribute `service.name`, so log events can be correlated per service in a multi-container environment.
- **Central server**: [Seq](https://datalust.co/seq) at `http://localhost:5341` — provides searching, filtering, and dashboard capabilities over structured log data.
- See [ADR-0008](../adr/0008-seq-for-centralized-logging.md).

## 8.4 Health Monitoring

- API services and the WebApp expose a health-check endpoint at `/hc`.
- Implemented using Spring Boot Actuator (only the `health` endpoint is exposed, mapped to `/hc`).
- Services with SQL Server dependencies also check database connectivity.
- Docker `HEALTHCHECK` statements call the `/hc` endpoint every 30 seconds:
  ```
  HEALTHCHECK --interval=30s --timeout=3s --retries=1 CMD curl --silent --fail http://localhost:5100/hc || exit 1
  ```

## 8.5 Resilience

- **Library**: No resilience library. Startup retries use a small hand-written `Retry` helper in the `infrastructure-messaging` library; the WebApp uses the `RetryTemplate` from Spring Framework 7 core (`org.springframework.core.retry`) plus a try/catch fallback. See [ADR-0003](../adr/0003-java-as-implementation-platform.md).
- **Where applied**:
  - Database connections (SQL Server startup can be slow).
  - Message broker connections (RabbitMQ might not be ready at startup).
  - HTTP calls from WebApp to backend APIs (with fallback to offline page after max retries).
- **Pattern**: Fixed-delay retry. Services log that they are unable to connect to RabbitMQ / SQL Server and will retry during startup until dependencies are available.

## 8.6 Mapping

- **Approach**: Static `createFrom(source)` factory methods on target types — used to map between POJOs/records (events → models).
- Each target type owns its own construction logic from a given source type (e.g. `Customer.createFrom(customerRegistered)`).
- No external mapping library is used; mapping code lives in the codebase and is covered by the regular test suite.

## 8.7 API Documentation

- **Library**: [springdoc-openapi](https://springdoc.org/) — auto-generates OpenAPI documentation and an interactive Swagger UI (at `/swagger`) for all Spring MVC Web APIs.

## 8.8 HTTP Client Abstraction

- **Library**: Spring Framework [HTTP Interface clients](https://docs.spring.io/spring-framework/reference/integration/rest-clients.html#rest-http-interface) — typed HTTP clients generated from annotated (`@HttpExchange`) interface definitions, backed by `RestClient`. Used by the WebApp to call backend APIs. (Part of Spring Framework; no extra library needed.)

## 8.9 Security

This is a demo application and does **not** implement:
- Authentication or authorization
- HTTPS/TLS between services
- Secret management (connection strings are in configuration files; see backlog item B2 in the [known-issues backlog](../quirks-backlog.md))

In a production environment, these would be essential additions.

---
[← Back to arc42 index](arc42.md)
