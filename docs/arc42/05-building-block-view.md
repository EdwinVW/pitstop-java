# 5. Building Block View

## 5.1 Level 1 — System Context

The entire Pitstop system decomposes into the following top-level building blocks:

![Building Blocks Level 1](img/05-building-blocks-L1.png)

*Diagram source: [diagrams/05-building-blocks-L1.puml](diagrams/05-building-blocks-L1.puml)*

## 5.2 Level 2 — Building Blocks

### WebApp

| Aspect | Description |
|--------|-------------|
| **Responsibility** | Web-based front-end for garage employees. Manages customers, vehicles, and workshop planning. |
| **Technology** | Spring MVC, Thymeleaf views, Vite (asset bundling, via pnpm). Maven project `web-app/`. |
| **Communication** | Calls Customer, Vehicle, and Workshop Management APIs via Spring HTTP Interface clients (`@HttpExchange` on `RestClient`). Has no knowledge of the message broker or other services. |
| **Internal structure** | Controllers, Views (Thymeleaf templates), ViewModels, REST clients (HTTP Interface clients), Commands, mapping via `createFrom(...)` factories. |

### Customer Management API

| Aspect | Description |
|--------|-------------|
| **Responsibility** | Manages customers — register and retrieve (list/by ID). |
| **Bounded context** | Customer Management (supporting). |
| **Design approach** | CRUD with Spring Data JPA. Flyway migrates the database on startup (the database itself is created first if it does not exist). Maven project `customer-management-api/`. |
| **Commands handled** | `RegisterCustomer` |
| **Events published** | `CustomerRegistered` |
| **Database** | `CustomerManagement` (SQL Server) |

### Vehicle Management API

| Aspect | Description |
|--------|-------------|
| **Responsibility** | Manages vehicles — register and retrieve (list/by ID). |
| **Bounded context** | Vehicle Management (supporting). |
| **Design approach** | CRUD with Spring Data JPA. Flyway migrates the database on startup (the database itself is created first if it does not exist). Maven project `vehicle-management-api/`. |
| **Commands handled** | `RegisterVehicle` |
| **Events published** | `VehicleRegistered` |
| **Database** | `VehicleManagement` (SQL Server) |

### Workshop Management API

| Aspect | Description |
|--------|-------------|
| **Responsibility** | Manages maintenance jobs — plan and finish jobs. Core bounded context of the system. |
| **Bounded context** | Workshop Management (core). |
| **Design approach** | DDD with Aggregates + Event Sourcing. Commands are transformed into events; aggregate state is reconstructed by replaying stored events. Data access with Spring `JdbcClient`. Maven project `workshop-management-api/`. |
| **Commands handled** | `PlanMaintenanceJob`, `FinishMaintenanceJob` |
| **Events published** | `WorkshopPlanningCreated`, `MaintenanceJobPlanned`, `MaintenanceJobFinished` |
| **Databases** | `WorkshopManagementEventStore` (event store), `WorkshopManagement` (read-model / reference data) |

### Workshop Management Event Handler

| Aspect | Description |
|--------|-------------|
| **Responsibility** | Consumes events from the message broker and builds a read-model with cached Customer and Vehicle data for the Workshop Management bounded context. |
| **Events handled** | `CustomerRegistered`, `VehicleRegistered`, `MaintenanceJobPlanned`, `MaintenanceJobFinished` |
| **Design note** | Ensures Workshop Management can operate autonomously even when Customer or Vehicle services are offline. Data access with Spring Data JPA + Flyway. Maven project `workshop-management-event-handler/`. |
| **Database** | `WorkshopManagement` (shared with Workshop Management API) |

### Notification Service

| Aspect | Description |
|--------|-------------|
| **Responsibility** | Sends email notifications to customers who have a maintenance job planned for the current day. |
| **Events handled** | `CustomerRegistered`, `DayHasPassed`, `MaintenanceJobPlanned`, `MaintenanceJobFinished` |
| **External dependency** | SMTP (MailDev in development). |
| **Database** | `Notification` (SQL Server, `JdbcClient`) — caches customer and job data. Maven project `notification-service/`. |

### Invoice Service

| Aspect | Description |
|--------|-------------|
| **Responsibility** | Creates and emails invoices for finished maintenance jobs. Invoices are HTML emails sent to PrestoPrint (fictitious). |
| **Events handled** | `CustomerRegistered`, `DayHasPassed`, `MaintenanceJobPlanned`, `MaintenanceJobFinished` |
| **External dependency** | SMTP (MailDev in development). |
| **Database** | `Invoicing` (SQL Server, `JdbcClient`) — caches customer and job data. Maven project `invoice-service/`. |

### Time Service

| Aspect | Description |
|--------|-------------|
| **Responsibility** | Publishes `DayHasPassed` events to signal time progression. Enables deterministic, testable time-dependent behaviour. |
| **Events published** | `DayHasPassed` |
| **Design note** | No database. Externalises time as an event rather than relying on system clocks or cron jobs. See [ADR-0005](../adr/0005-time-service-for-time-progression.md). Maven project `time-service/`. |

### Auditlog Service

| Aspect | Description |
|--------|-------------|
| **Responsibility** | Consumes all events from the message broker and persists them for audit purposes. |
| **Events handled** | All domain events. |
| **Storage** | No database: every message is appended to a daily text file (`{yyyy-MM-dd}-auditlog.txt`, in `/var/log/pitstop/auditlog` inside the container). Maven project `auditlog-service/`. |

### infrastructure-messaging (Shared Library)

| Aspect | Description |
|--------|-------------|
| **Responsibility** | Provides broker-agnostic abstractions (`MessagePublisher`, `MessageHandler`) and the RabbitMQ implementation (plain `com.rabbitmq:amqp-client`, no Spring). Maven artifact `nl.pitstop:pitstop-infrastructure-messaging`, distributed through the `pitstop-java-sdk-base` Docker image (locally: `scripts/install-messaging-lib.sh`). |
| **Key interfaces** | `MessagePublisher.publishMessage(messageType, message, routingKey)`, `MessageHandler.start(callback)` / `stop()`, `MessageHandlerCallback.handleMessage(messageType, body)` |
| **Implementation** | `RabbitMqMessagePublisher` — creates the durable fanout exchange; publishes with the `MessageType` header; retries the initial connection (up to 9 retries, 5 s apart). `RabbitMqMessageHandler` — creates the exchange, declares and binds the queue, consumes with manual ack; retries the initial connection (up to 9 retries, 5 s apart). |
| **Design note** | Broker can be swapped by providing a new implementation of the interfaces. See [ADR-0009](../adr/0009-infrastructure-messaging-abstraction.md). |

## 5.3 Level 3 — Workshop Management API (Core Domain)

The Workshop Management API is the most architecturally interesting component, using DDD and Event Sourcing:

![Building Blocks Level 3](img/05-building-blocks-L3.png)

*Diagram source: [diagrams/05-building-blocks-L3.puml](diagrams/05-building-blocks-L3.puml)*

- **Controllers** receive HTTP commands and delegate to command handlers.
- **Command Handlers** load the aggregate from the event store (by replaying events), execute the command, and persist new events.
- **WorkshopPlanning Aggregate** encapsulates business rules. Commands are transformed into events internally; the aggregate handles events to mutate its state.
- **Event Source Repository** reads/writes events from/to the `WorkshopManagementEventStore` database.
- **Ref Data Repository** reads cached Customer and Vehicle data from the `WorkshopManagement` database (populated by the Event Handler).
- **Message Publisher** publishes domain events to RabbitMQ after successful persistence.

---
[← Back to arc42 index](arc42.md)
