# Pitstop message catalog

This catalog is the contract between the Pitstop services. Every service is built and tested against it (and against the sample files in [`samples/`](samples/)), never against a running peer. It covers:

- the **events** that services publish to RabbitMQ;
- the **HTTP commands** that the WebApp sends to the APIs.

The messaging code lives in the library `nl.pitstop:pitstop-infrastructure-messaging` ([`../infrastructure-messaging`](../infrastructure-messaging)). The library defines no concrete messages: each service declares its own records, with only the fields it needs (unknown properties are ignored when reading).

## Wire format

| Aspect | Rule |
|---|---|
| Encoding | JSON, UTF-8 |
| Property names | camelCase (the record component names) |
| Base properties | Every message (event or command) starts with `messageId` and `messageType` |
| `messageId` | UUID string with dashes, e.g. `"1d3e5f7a-2b4c-4d6e-8f0a-1b2c3d4e5f60"`; a new one per message |
| `messageType` | Simple class name of the message, e.g. `"CustomerRegistered"`. Records fill it in a convenience constructor (`CustomerRegistered.class.getSimpleName()`) |
| `UUID` fields | UUID string with dashes |
| `LocalDateTime` fields | ISO-8601 local date-time **without offset**: `yyyy-MM-dd'T'HH:mm:ss[.fraction]`, e.g. `"2026-11-26T08:00:00"`. Seconds are always written; a fraction only when non-zero. Readers accept any fraction length |
| Enums | camelCase strings, e.g. `IN_PROGRESS` → `"inProgress"` (no message uses an enum today) |
| Nested objects | Named objects (`customerInfo`, `vehicleInfo`) |
| `null` | Written as `null` |
| Unknown properties | Ignored by readers, so a consumer can declare a subset of the fields |
| Polymorphism | None: no type info in the JSON. Consumers switch on the `MessageType` header and read the body into their own record |

Customer ids are strings, not UUIDs: the WebApp generates them as a UUID **without** dashes (32 hex characters). Job ids are UUIDs.

## RabbitMQ topology

```mermaid
flowchart LR
  CM[CustomerManagementAPI] --> X
  VM[VehicleManagementAPI] --> X
  WM[WorkshopManagementAPI] --> X
  TS[TimeService] --> X
  X{{"Exchange 'Pitstop'<br/>fanout, durable"}} --> QA[Queue Auditlog] --> AS[AuditlogService]
  X --> QN[Queue Notifications] --> NS[NotificationService]
  X --> QI[Queue Invoicing] --> IS[InvoiceService]
  X --> QW[Queue WorkshopManagement] --> EH[WorkshopManagementEventHandler]
```

| Element | Value |
|---|---|
| Exchange | `Pitstop`, type `fanout`, durable, not auto-delete. Declared by every publisher and handler |
| Routing key | `""` (a fanout exchange ignores it; every queue gets every message) |
| Queues | `Auditlog`, `Notifications`, `Invoicing`, `WorkshopManagement`: durable, non-exclusive, not auto-delete, bound to `Pitstop` with routing key `""`. Each handler declares and binds its own queue |
| Header `MessageType` | The message type name, e.g. `CustomerRegistered` (identical to the body's `messageType`) |
| `contentType` | `application/json` |
| Delivery mode | Not set, so messages are **transient** (known issue): they are lost if RabbitMQ restarts |
| Acknowledgement | Manual. A handler acks when its callback returns `true`. On `false` the message is neither acked nor nacked (known issue); on an exception it is not acked |
| Prefetch (`basicQos`) | Not set (unlimited) |

Because every queue receives every message, a consumer must **ack the types it does not handle** (return `true`), or they pile up as unacked messages.

### Who consumes what

| Message | Auditlog | Notifications | Invoicing | WorkshopManagement |
|---|:-:|:-:|:-:|:-:|
| CustomerRegistered | ✓ | ✓ | ✓ | ✓ |
| VehicleRegistered | ✓ | | | ✓ |
| WorkshopPlanningCreated | ✓ | | | |
| MaintenanceJobPlanned | ✓ | ✓ | ✓ | ✓ |
| MaintenanceJobFinished | ✓ | ✓ | ✓ | ✓ |
| DayHasPassed | ✓ | ✓ | ✓ | |

AuditlogService writes every message to its audit log, whatever the type.

## Events

The tables list every field the producer sends. Consumers may declare fewer (see "Used by").

### CustomerRegistered

A new customer was registered.

- **Producer:** CustomerManagementAPI, after `POST /api/customers` stored the customer.
- **Consumers:** WorkshopManagementEventHandler, NotificationService, InvoiceService, AuditlogService.
- **Sample:** [`samples/CustomerRegistered.json`](samples/CustomerRegistered.json)

| Field | Type | Notes / used by |
|---|---|---|
| `messageId` | UUID | |
| `messageType` | String | `"CustomerRegistered"` |
| `customerId` | String | 32 hex characters, no dashes. All consumers |
| `name` | String | All consumers |
| `address` | String | Invoicing |
| `postalCode` | String | Invoicing |
| `city` | String | Invoicing |
| `telephoneNumber` | String | WorkshopManagement, Notifications |
| `emailAddress` | String | Notifications |

### VehicleRegistered

A new vehicle was registered for a customer.

- **Producer:** VehicleManagementAPI, after `POST /api/vehicles` stored the vehicle.
- **Consumers:** WorkshopManagementEventHandler, AuditlogService.
- **Sample:** [`samples/VehicleRegistered.json`](samples/VehicleRegistered.json)

| Field | Type | Notes |
|---|---|---|
| `messageId` | UUID | |
| `messageType` | String | `"VehicleRegistered"` |
| `licenseNumber` | String | Format `^((\d{1,3}\|[a-z]{1,3})-){2}(\d{1,3}\|[a-z]{1,3})$` (case-insensitive), e.g. `AB-123-C`. Always upper case: the VehicleManagementAPI normalizes it before storing and publishing. |
| `brand` | String | |
| `type` | String | |
| `ownerId` | String | The `customerId` of the owner |

### WorkshopPlanningCreated

The planning of a workshop day was created (the first job planned on that day creates it).

- **Producer:** WorkshopManagementAPI, during `POST /api/workshopplanning/{planningDate}/jobs`, published **before** the `MaintenanceJobPlanned` of the same request.
- **Consumers:** AuditlogService only. The other consumers ignore it (and ack it).
- **Sample:** [`samples/WorkshopPlanningCreated.json`](samples/WorkshopPlanningCreated.json)

| Field | Type | Notes |
|---|---|---|
| `messageId` | UUID | |
| `messageType` | String | `"WorkshopPlanningCreated"` |
| `date` | LocalDateTime | The planning date at midnight, e.g. `"2026-11-26T00:00:00"` (a date-time, not a `LocalDate`) |

### MaintenanceJobPlanned

A maintenance job was planned.

- **Producer:** WorkshopManagementAPI, after `POST /api/workshopplanning/{planningDate}/jobs` stored the event.
- **Consumers:** WorkshopManagementEventHandler, NotificationService, InvoiceService, AuditlogService.
- **Sample:** [`samples/MaintenanceJobPlanned.json`](samples/MaintenanceJobPlanned.json)

| Field | Type | Notes / used by |
|---|---|---|
| `messageId` | UUID | |
| `messageType` | String | `"MaintenanceJobPlanned"` |
| `jobId` | UUID | All consumers |
| `startTime` | LocalDateTime | Planned start. WorkshopManagement, Notifications |
| `endTime` | LocalDateTime | Planned end. WorkshopManagement, Notifications |
| `customerInfo` | object | All consumers |
| `customerInfo.id` | String | The `customerId` |
| `customerInfo.name` | String | |
| `customerInfo.telephoneNumber` | String | |
| `vehicleInfo` | object | All consumers |
| `vehicleInfo.licenseNumber` | String | Always upper case: the WorkshopManagementAPI normalizes it (`LicenseNumber` value object). |
| `vehicleInfo.brand` | String | |
| `vehicleInfo.type` | String | |
| `description` | String | |

### MaintenanceJobFinished

A maintenance job was finished; the times are the **actual** start and end times.

- **Producer:** WorkshopManagementAPI, after `PUT /api/workshopplanning/{planningDate}/jobs/{jobId}/finish` stored the event.
- **Consumers:** WorkshopManagementEventHandler, NotificationService, InvoiceService, AuditlogService.
- **Sample:** [`samples/MaintenanceJobFinished.json`](samples/MaintenanceJobFinished.json)

| Field | Type | Notes / used by |
|---|---|---|
| `messageId` | UUID | |
| `messageType` | String | `"MaintenanceJobFinished"` |
| `jobId` | UUID | All consumers (Notifications only uses this field) |
| `startTime` | LocalDateTime | Actual start. WorkshopManagement, Invoicing |
| `endTime` | LocalDateTime | Actual end. WorkshopManagement, Invoicing |
| `notes` | String | WorkshopManagement |

### DayHasPassed

A day has passed: the trigger for sending reminders and invoices.

- **Producer:** TimeService, once every 24 hours after it started (known issue: not at midnight).
- **Consumers:** NotificationService (reminders for the jobs planned **today**), InvoiceService (invoices for finished jobs), AuditlogService.
- **Sample:** [`samples/DayHasPassed.json`](samples/DayHasPassed.json)

| Field | Type | Notes |
|---|---|---|
| `messageId` | UUID | |
| `messageType` | String | `"DayHasPassed"` |

## HTTP commands (WebApp → APIs)

The WebApp calls the APIs with JSON bodies in the same wire format as the events (including `messageId` and `messageType`). Routes are lowercase (Spring matches paths case-sensitively). The command samples live in [`samples/commands/`](samples/commands/); they are kept apart from the events, because `scripts/publish-test-message.sh <MessageType>` publishes `samples/<MessageType>.json` to RabbitMQ, and commands are never published.

### Endpoints

| API (port) | Method and path | Body | Responses |
|---|---|---|---|
| CustomerManagementAPI (5100) | `GET /api/customers` | | 200 with all customers |
| | `GET /api/customers/{customerId}` | | 200 with the customer, 404 |
| | `POST /api/customers` | `RegisterCustomer` | 201 with `Location: /api/customers/{customerId}` and the customer (publishes `CustomerRegistered`); 400 on an invalid body; 500 on a database error |
| VehicleManagementAPI (5000) | `GET /api/vehicles` | | 200 with all vehicles |
| | `GET /api/vehicles/{licenseNumber}` | | 200 with the vehicle, 404 |
| | `POST /api/vehicles` | `RegisterVehicle` | 201 with `Location: /api/vehicles/{licenseNumber}` and the vehicle (publishes `VehicleRegistered`); 400 on an invalid body, or with the text ``The specified license-number '<licenseNumber>' was not in the correct format.``; 500 on a database error |
| WorkshopManagementAPI (5200) | `GET /api/workshopplanning/{planningDate}` | | 200 with the planning and its jobs, 404 (also for an invalid date: known issue) |
| | `GET /api/workshopplanning/{planningDate}/jobs/{jobId}` | | 200 with the job, 404; 400 on an invalid date or `jobId` |
| | `POST /api/workshopplanning/{planningDate}/jobs` | `PlanMaintenanceJob` | 201 with `Location: /api/workshopplanning/nl.pitstop.workshopmanagementapi.domain.valueobjects.WorkshopPlanningId` (the type name of the route value, not the date: known issue) and the planning (publishes `WorkshopPlanningCreated` for a new day, then `MaintenanceJobPlanned`); 409 with `{"errorMessage": "..."}` on a business-rule violation; 400 on an invalid date or body; 500 on a concurrency conflict |
| | `PUT /api/workshopplanning/{planningDate}/jobs/{jobId}/finish` | `FinishMaintenanceJob` | 200 (publishes `MaintenanceJobFinished`); 404 when the planning or the job does not exist; 409 `{ errorMessage }` when the job is already finished; 400 on an invalid date, `jobId` or body (the job finished is the body's `jobId`: known issue); 500 on a concurrency conflict |
| | `GET /api/refdata/customers` | | 200 with the replicated customers |
| | `GET /api/refdata/customers/{customerId}` | | 200 with the customer, 404 |
| | `GET /api/refdata/vehicles` | | 200 with the replicated vehicles |
| | `GET /api/refdata/vehicles/{licenseNumber}` | | 200 with the vehicle, 404 |

`{planningDate}` is formatted `yyyy-MM-dd` (the WebApp sends that; the planning id has the same format). The API also accepts an ISO date-time and ignores its time; other notations (e.g. `11-26-2026`) are invalid. `{jobId}` must be a UUID with dashes (known issue). The WebApp reaches the APIs at `http://<host:port>/api` (from its configuration).

There is no endpoint to register a planning explicitly: a planning is created implicitly by planning its first job (a `RegisterPlanning` command exists, but no API implements it: a known issue). It is not part of this contract.

### RegisterCustomer

`POST /api/customers`. Sample: [`samples/commands/RegisterCustomer.json`](samples/commands/RegisterCustomer.json)

| Field | Type | Notes |
|---|---|---|
| `messageId` | UUID | |
| `messageType` | String | `"RegisterCustomer"` |
| `customerId` | String | Generated by the WebApp: a UUID without dashes |
| `name` | String | |
| `address` | String | |
| `postalCode` | String | |
| `city` | String | |
| `telephoneNumber` | String | |
| `emailAddress` | String | |

### RegisterVehicle

`POST /api/vehicles`. Sample: [`samples/commands/RegisterVehicle.json`](samples/commands/RegisterVehicle.json)

| Field | Type | Notes |
|---|---|---|
| `messageId` | UUID | |
| `messageType` | String | `"RegisterVehicle"` |
| `licenseNumber` | String | Validated by the API (see `VehicleRegistered`) |
| `brand` | String | |
| `type` | String | |
| `ownerId` | String | The `customerId` of the owner |

### PlanMaintenanceJob

`POST /api/workshopplanning/{planningDate}/jobs`. Sample: [`samples/commands/PlanMaintenanceJob.json`](samples/commands/PlanMaintenanceJob.json)

| Field | Type | Notes |
|---|---|---|
| `messageId` | UUID | |
| `messageType` | String | `"PlanMaintenanceJob"` |
| `jobId` | UUID | Generated by the WebApp |
| `startTime` | LocalDateTime | Planned start. Must be on the same day as `endTime`; meant to be `{planningDate}`, but that is not checked (known issue) |
| `endTime` | LocalDateTime | Planned end |
| `customerInfo` | object | `{id, name, telephoneNumber}`, as in `MaintenanceJobPlanned` |
| `vehicleInfo` | object | `{licenseNumber, brand, type}`, as in `MaintenanceJobPlanned` |
| `description` | String | |

### FinishMaintenanceJob

`PUT /api/workshopplanning/{planningDate}/jobs/{jobId}/finish`. Sample: [`samples/commands/FinishMaintenanceJob.json`](samples/commands/FinishMaintenanceJob.json)

| Field | Type | Notes |
|---|---|---|
| `messageId` | UUID | |
| `messageType` | String | `"FinishMaintenanceJob"` |
| `jobId` | UUID | The job to finish. Meant to equal `{jobId}` in the path, but only this one is used (known issue) |
| `startTime` | LocalDateTime | Actual start |
| `endTime` | LocalDateTime | Actual end |
| `notes` | String | |

## About the samples

- The samples tell one consistent story: customer `Jan Jansen` registers vehicle `AB-123-C`, a job is planned on 2026-11-26 from 08:00 to 11:00 and finished at 11:30. Publishing them in the order customer → vehicle → planning created → job planned → job finished → day has passed exercises every consumer.
- The sample files contain fixed dates, but `scripts/publish-test-message.sh` replaces the date part of `date`, `startTime` and `endTime` with today's date (override with `SAMPLE_DATE=yyyy-MM-dd`). NotificationService only sends reminders for jobs that start **today**, so this keeps the customer → job planned → `DayHasPassed` flow working on any day.
- The library's test `SampleRoundTripTest` reads every sample into a record and writes it back, and fails when a sample and the record shape drift apart. Update both together.
