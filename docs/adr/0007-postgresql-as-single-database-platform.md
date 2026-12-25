# ADR-0007: PostgreSQL as the Single Database Platform

## Status
Accepted

## Date
2026-04-06

## Context
Each microservice that requires persistence owns its own database schema, in line with the database-per-service principle. The services have varying persistence needs:

- **CustomerManagementAPI / VehicleManagementAPI**: Simple relational CRUD data.
- **WorkshopManagementAPI**: An event store — a sequence of domain events used to reconstruct aggregate state.
- **WorkshopManagementEventHandler**: A relational read model built from incoming events.
- **InvoiceService / NotificationService**: Relational reference data (customers, vehicles, maintenance jobs) consumed from events.
- **AuditlogService**: An append-only log of all system events.

Polyglot persistence — choosing the storage technology best suited to each service — could be justified: a document store for the audit log, a dedicated event database (e.g., EventStoreDB) for the event store, or a lightweight embedded database for simple read models.

Pitstop is used for talks and workshops, where many attendees bring an Apple Silicon Mac. The database platform must therefore:

- run natively in Docker on arm64 **and** x64 (Windows, Linux, Intel and Apple Silicon Macs);
- support the data access technologies of the services: Spring Data JPA (Hibernate) with Flyway migrations (CustomerManagementAPI, VehicleManagementAPI, WorkshopManagementEventHandler) and plain SQL with Spring `JdbcClient` (WorkshopManagementAPI, InvoiceService, NotificationService), see [ADR-0003](0003-java-as-implementation-platform.md).

## Decision
**PostgreSQL** (official `postgres` image, Debian-based) is the database platform for all services that require persistence. One server hosts the six databases, one per service.

- **Data access**: the PostgreSQL JDBC driver (`org.postgresql:postgresql`), Hibernate's PostgreSQL dialect, and `flyway-database-postgresql` for the migrations. One `V1__initial.sql` migration per JPA service.
- **Database creation**: every service creates its own database at startup, from a connection to the `postgres` maintenance database (`pg_database` check + `CREATE DATABASE`).
- **Naming**: lowercase table and column names without separators (`customer`, `licensenumber`). The Flyway DDL, the `@Table`/`@Column` names and the `JdbcClient` SQL are all unquoted PascalCase (`select * from Customer`), which PostgreSQL folds to the same lowercase names.
- **Date and time**: `LocalDateTime` maps to `timestamp` (without time zone): job start/end times, the invoice date and the event store `Timestamp` are wall-clock times.
- **String comparison** is case-sensitive (PostgreSQL default). All lookups are on generated ids or values that flow unchanged through events; license numbers are normalized to upper case before they are stored, published and looked up.
- **Health check**: Spring Boot Actuator's `DataSourceHealthIndicator`; WorkshopManagementAPI checks both its databases.
- **Tests**: no automated tests against a real PostgreSQL (see TD4 in [chapter 11](../arc42/11-risks-and-technical-debt.md#112-technical-debt)).

## Rationale
The primary motivation for a *single* platform is pragmatism: using one database technology across all services avoids introducing multiple database engines into the infrastructure, which would increase the operational footprint and the number of technologies a developer must understand to work with the solution.

From a learning perspective, the focus of this solution is on microservices architecture patterns — not on demonstrating polyglot persistence. Introducing multiple database technologies would broaden the scope without contributing to the core educational goals. A relational database can adequately serve all the persistence needs present in this solution, even where a specialised store might be a more natural fit in a production context.

PostgreSQL fits the constraints best:

- Official multi-architecture images, maintained by the Docker community and the PostgreSQL project, so the same setup runs natively on every attendee's machine.
- A complete feature set: CTEs, window functions, partial indexes, `MERGE`, identity columns, `insert ... on conflict`, transactional DDL, and `CREATE TABLE IF NOT EXISTS` for idempotent schema creation.
- First-class support in the Java ecosystem: a mature JDBC driver, a Hibernate dialect, Flyway support and an Actuator health indicator that works out of the box.
- Open source and free to use, without editions or licence terms to explain in a workshop.

Lowercase names keep the hand-written SQL readable, without quoting noise and without a custom naming strategy.

## Consequences

### Positive
- Single database technology to install, configure, and operate locally (one Docker container).
- Developers only need familiarity with one database platform to work across all services.
- Keeps the infrastructure footprint and cognitive overhead of the solution to a minimum.
- Pitstop runs natively on Apple Silicon Macs and on x64.

### Negative
- Not representative of polyglot persistence, which is a common and legitimate approach in real-world microservices systems.
- Some persistence patterns are a less natural fit for a relational database — notably the append-only audit log and the event store, which would map more naturally to a document store or a dedicated event database such as EventStoreDB.
- All services share a dependency on a single running PostgreSQL server, which in production would be a scalability and isolation concern.
- String comparison is case-sensitive: `ab-12-cd` doesn't match `AB-12-CD` in SQL. Values used in lookups must be normalized before they are stored (as is done for license numbers).
- PostgreSQL aborts a whole transaction after an error. Code must never catch a database error and continue within the same transaction.
- Cross-database queries aren't possible; tools such as the UI test's `DatabaseCleaner` open one connection per database.
- PostgreSQL has no `CREATE DATABASE IF NOT EXISTS`, so every service carries a small piece of code that creates its database.

## Alternatives Considered
- **MySQL / MariaDB**: native arm64 images and good JDBC support, but a smaller feature set for this solution (no partial indexes, no transactional DDL). Rejected.
- **Polyglot persistence**: Selecting the optimal storage technology per service (e.g., EventStoreDB for the event store, a document store for the audit log). More representative of real-world microservices, but out of scope for a solution focused on other architectural patterns. Rejected to keep the infrastructure footprint small and the solution focused.
