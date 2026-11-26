# ADR-0010: camelCase JSON Wire Format for Messages

## Status
Accepted

## Date
2026-11-26

## Context
The services communicate through events published on RabbitMQ ([ADR-0004](0004-rabbitmq-as-message-broker.md)) and through HTTP commands from the WebApp to the APIs. Because the services are autonomous ([ADR-0001](0001-microservices-architecture.md)), the shape of these messages is the contract between them, and it should be deliberate rather than a side effect of whatever a serializer happens to produce.

Some messages carry nested data, e.g. `MaintenanceJobPlanned` (and the `PlanMaintenanceJob` command) contain the customer and the vehicle the job is planned for. That data can be modelled as positional structures or as named objects.

## Decision
Messages use a **camelCase JSON wire format** that maps one-to-one onto the Java message records:

- JSON property names in **camelCase** (the record component names): `messageId`, `messageType`, `customerId`, ...
- **Named nested objects**: `customerInfo { id, name, telephoneNumber }` and `vehicleInfo { licenseNumber, brand, type }`.
- `contentType=application/json` and UTF-8 on every published message.
- Date-times as ISO-8601 local date-times without offset; unknown properties are ignored by readers; no type information in the JSON.

The **RabbitMQ topology** is independent of the serialization: a single durable fanout exchange `Pitstop`, routing key `""`, the message type in the `MessageType` AMQP header, and one durable queue per consuming service (`Auditlog`, `Notifications`, `Invoicing`, `WorkshopManagement`). Messages are published non-persistent (known issue Q8 in the [known-issues backlog](../quirks-backlog.md)).

The contract is documented in `src/contracts/message-catalog.md`, with a sample JSON file per message in `src/contracts/samples/`.

## Rationale
- **Readability and learnability**: Pitstop is a reference implementation. `customerInfo.name` explains itself; a positional `Item2` does not.
- **No Jackson workarounds**: the format is exactly what Jackson produces for a record with its defaults, so no naming-strategy overrides or custom (de)serializers are needed in any service.
- **Explicit contract**: a documented camelCase catalog with sample files is a clean contract between autonomous services, and can be used to test each service in isolation.
- **No type information**: the `MessageType` header tells a consumer what it receives, so consumers do not depend on the publisher's Java class names.

## Consequences

### Positive
- Message records map one-to-one onto the JSON, with Jackson's defaults and no custom serializers.
- The message catalog is readable on its own and can be used to test each service in isolation (`scripts/publish-test-message.sh`).
- Consumers can rely on `contentType`, which also makes messages easier to inspect in the RabbitMQ management UI.

### Negative
- The event store of the WorkshopManagementAPI stores its `EventData` in the same format, so a future change of the wire format also requires migrating (or upcasting) the stored events.
- Ignoring unknown properties makes additive changes safe, but there is no schema validation: a renamed property silently arrives as `null` in a consumer that was not updated.

## Alternatives Considered
- **Positional nested data** (tuple-like structures such as `Item1`, `Item2`, `Item3`): More compact in code, but the field names are lost on the wire, so the contract does not explain itself. Rejected.
- **Type information in the JSON** (Jackson polymorphic typing / `@JsonTypeInfo`): Would allow polymorphic deserialization without the `MessageType` header, but couples consumers to the publisher's Java class names and widens the deserialization attack surface. Rejected.
- **A binary format with a schema registry** (Avro or Protobuf): Stronger guarantees for contract evolution, but adds a schema registry, code generation and tooling that do not contribute to the architectural teaching goals. Rejected.
