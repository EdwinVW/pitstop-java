# 8. Cross-cutting Concepts

## 8.1 Messaging and Event-Driven Communication

All inter-service communication is asynchronous and event-driven via RabbitMQ:

- **Publishing**: Services use `MessagePublisher.publishMessage(messageType, message, routingKey)` to publish domain events.
- **Consuming**: Background services implement `MessageHandlerCallback.handleMessage(messageType, body)` and register with `MessageHandler.start(callback)`.
- **Exchange type**: Fanout — every subscribed queue receives every message. All services use the single exchange `Pitstop` with routing key `""`; the message type travels in the `MessageType` AMQP header.
- **Wire format**: JSON in camelCase, `contentType=application/json`, UTF-8. The message contract (fields and sample messages) is documented in `src/contracts/message-catalog.md`. See [ADR-0010](../adr/0010-message-wire-format.md).
- **Reliability**: Manual message acknowledgement (no auto-ack). A message is acknowledged when the callback returns `true`. Note that the workers return `true` even when handling fails (they log the error), so failed messages are not redelivered (a known issue).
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

Each service has its own database on the shared PostgreSQL server ([ADR-0007](../adr/0007-postgresql-as-single-database-platform.md)):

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

All databases are automatically created on first startup. PostgreSQL has no `CREATE DATABASE IF NOT EXISTS`, so every service connects to the `postgres` maintenance database first, checks `pg_database`, and runs `CREATE DATABASE "<Name>"` when needed. The name is quoted, so the database keeps its PascalCase name (`CustomerManagement`); a concurrent create by another instance (SQLState `42P04` or `23505`) is ignored.

- **JPA services**: a `FlywayMigrationStrategy` (`DatabaseInitializer` / `DbInitializer`) creates the database before Flyway runs the migrations; Hibernate (`ddl-auto=validate`) then checks the mapping against the migrated schema.
- **`JdbcClient` services**: `PostgresDatabaseCreator` creates the database; the repository then runs `CREATE TABLE IF NOT EXISTS`.
- Both retry while PostgreSQL is not yet available. The event-store database (`WorkshopManagementEventStore`) is created by the WorkshopManagementAPI.

### Naming

PostgreSQL folds unquoted names to lowercase. All tables and columns therefore have **lowercase names without separators** (`customer`, `licensenumber`):

- The Flyway migrations, the JPA mapping (`@Table(name = "Customer")`, `@Column(name = "CustomerId")` with `PhysicalNamingStrategyStandardImpl`) and the `JdbcClient` SQL (`select * from Customer where CustomerId = :CustomerId`) all use unquoted PascalCase, which PostgreSQL folds to the same names.
- `JdbcClient`'s row mapping matches the lowercase column names to the camelCase record components (`customerid` → `customerId`).
- Never quote a table or column name in hand-written SQL (`"Customer"` is a different, non-existing table). Database names are the exception: they are PascalCase and quoted (`"CustomerManagement"`).

### Data Types

- Text uses `varchar(n)` when there is a maximum length and `text` otherwise. PostgreSQL text is always Unicode, so non-Latin characters and emoji are stored correctly.
- Ids generated as GUIDs in the read model use `uuid`.
- Flags use `boolean` (literals `true`/`false`; PostgreSQL doesn't cast an integer to a boolean).
- Money uses `numeric`.
- Date and time values are `LocalDateTime` in Java and `timestamp` (without time zone) in the database: job start/end times, the invoice date and the event store `Timestamp` are wall-clock times.

### SQL Conventions (`JdbcClient`)

- Named `:Name` parameters, bound with `.param("Name", value)`.
- `insert into` and `delete from`: PostgreSQL requires `into` and `from`.
- PostgreSQL aborts a transaction after an error: never catch a database error and continue in the same transaction. The event store rolls back in a `finally`; the EventHandler handles a duplicate key after the rollback of the message's transaction.
- String comparison is case-sensitive. All lookups are on generated ids or values that flow unchanged through events; license numbers are normalized to upper case by the VehicleManagementAPI and the WorkshopManagementAPI (`LicenseNumber` value object).
- There are no cross-database queries; tooling such as the UI test's `DatabaseCleaner` opens one connection per database.

### Connection Strings

Format: `jdbc:postgresql://<host>:<port>/<database>`, with user `postgres` and the demo password (see `docker-compose.yml`). The `dev` profile uses `localhost:5433`, the `prod` profile (Docker Compose) `postgres:5432`. The URL of the maintenance database is derived by replacing only the database part of the URL (keeping the parameters), never by string replacement of the database name.

### Inspecting the Databases

The PostgreSQL server is reachable from the host on `localhost:5433` (5433, so a locally installed PostgreSQL on 5432 doesn't get in the way). To look at the data:

- `docker exec -it postgres psql -U postgres -d <database>` (`\l` lists the databases, `\dt` the tables, `\d <table>` a table definition), or
- a PostgreSQL client such as the PostgreSQL extension for VS Code or DBeaver, with user `postgres` and the password from `docker-compose.yml`.

Because names are lowercase (see [Naming](#naming)), unquoted SQL such as `select * from Customer` works; the database name is case-sensitive (`-d CustomerManagement`).

## 8.3 Logging and Observability

- **Framework**: [Logback](https://logback.qos.ch/) (the Spring Boot default) through the SLF4J API, with structured logging: structured properties are added with the SLF4J fluent API (`addKeyValue`).
- **Sinks**: Console and Seq server. Seq is reached through the [OpenTelemetry Logback appender](https://github.com/open-telemetry/opentelemetry-java-instrumentation/tree/main/instrumentation/logback/logback-appender-1.0/library), which sends the log records via OTLP/HTTP to Seq's native ingestion endpoint (`/ingest/otlp/v1/logs`). See [ADR-0008](../adr/0008-seq-for-centralized-logging.md).
- **Enrichment**: The service name is sent as the OpenTelemetry resource attribute `service.name`, so log events can be correlated per service in a multi-container environment.
- **Central server**: [Seq](https://datalust.co/seq) at `http://localhost:5341` — provides searching, filtering, and dashboard capabilities over structured log data.
- See [ADR-0008](../adr/0008-seq-for-centralized-logging.md).

## 8.4 Health Monitoring

- API services and the WebApp expose a health-check endpoint at `/hc`.
- Implemented using Spring Boot Actuator (only the `health` endpoint is exposed, mapped to `/hc`).
- Services with a database also check database connectivity (Actuator's `DataSourceHealthIndicator`; the WorkshopManagementAPI checks both its databases).
- Docker `HEALTHCHECK` statements call the `/hc` endpoint every 30 seconds:
  ```
  HEALTHCHECK --interval=30s --timeout=3s --retries=1 CMD curl --silent --fail http://localhost:5100/hc || exit 1
  ```

## 8.5 Resilience

- **Library**: No resilience library. Startup retries use a small hand-written `Retry` helper in the `infrastructure-messaging` library; the WebApp uses the `RetryTemplate` from Spring Framework 7 core (`org.springframework.core.retry`) plus a try/catch fallback. See [ADR-0003](../adr/0003-java-as-implementation-platform.md).
- **Where applied**:
  - Database connections (PostgreSQL might not be ready at startup).
  - Message broker connections (RabbitMQ might not be ready at startup).
  - HTTP calls from WebApp to backend APIs (with fallback to offline page after max retries).
- **Pattern**: Fixed-delay retry. Services log that they are unable to connect to RabbitMQ / PostgreSQL and will retry during startup until dependencies are available.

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
- Secret management (connection strings are in configuration files)

In a production environment, these would be essential additions.

---
[← Back to arc42 index](arc42.md)
