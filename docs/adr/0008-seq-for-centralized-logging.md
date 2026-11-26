# ADR-0008: Seq for Centralized Logging, via Logback and OTLP

## Status
Accepted

## Date
2026-04-06

## Context
The solution runs as multiple independent services across several containers. Diagnosing issues and observing system behaviour requires log output from all services to be collectable, searchable, and viewable in one place. The logs should be structured (queryable properties such as the service name and the message type), rather than plain text lines.

Spring Boot logs through SLF4J with **Logback** as the default backend. So besides a log server, the solution needs a way to get structured Logback events into that server, with the service name attached.

Several centralized logging solutions are available:
- **Seq** — a structured log server with a web UI and a native OpenTelemetry (OTLP) ingestion endpoint
- **ELK stack** (Elasticsearch + Logstash + Kibana) — widely used, powerful, but operationally heavy
- **Grafana + Loki** — lightweight log aggregation with Grafana dashboards
- **Cloud-native solutions** (Azure Monitor, Application Insights, AWS CloudWatch) — managed, but introduce cloud-provider dependency

## Decision
**Seq** is used as the centralized log aggregation server. Services ship their logs to Seq over **OTLP**:

- All services log with **Logback** (the Spring Boot default) through the **SLF4J** API.
- Logs are exported to Seq with the **OpenTelemetry Logback appender** and Spring Boot's OpenTelemetry support with an OTLP/HTTP log exporter, to Seq's native ingestion endpoint (`/ingest/otlp/v1/logs`). Dependencies:
  - `org.springframework.boot:spring-boot-opentelemetry` (the OpenTelemetry SDK, the resource with `service.name`, and the log export), **not** `spring-boot-starter-opentelemetry`, which would also add Micrometer metrics and tracing exporters that push to an OpenTelemetry collector Pitstop does not have;
  - `io.opentelemetry:opentelemetry-exporter-otlp` (version from the Boot BOM);
  - `io.opentelemetry.instrumentation:opentelemetry-logback-appender-1.0`, which is not in the Boot BOM: its version is pinned in a pom property (`opentelemetry-instrumentation.version`, `2.34.0-alpha` for Boot 4.2.0), chosen so its OpenTelemetry BOM matches the SDK version Boot manages.
- Configuration: `management.opentelemetry.logging.export.otlp.transport: http` and `management.opentelemetry.logging.export.otlp.endpoint` per profile (the exporter is only created when the endpoint is set; the Boot 3 names `management.otlp.logging.*` are deprecated and not used):
  - `http://logserver/ingest/otlp/v1/logs` inside Docker Compose (profile `prod`; Seq listens on port 80 inside the network);
  - `http://localhost:5341/ingest/otlp/v1/logs` when running locally (profile `dev`).
- The OpenTelemetry resource attribute **`service.name`** identifies the service. Its value is the service name (e.g. `AuditlogService`; note `WorkshopManagementEventhandler`, known issue Q33), taken from `spring.application.name`.
- **Structured attributes** are added with the SLF4J 2 fluent API, e.g. `log.atInfo().addKeyValue("MessageType", messageType).log(...)`, and the appender in `logback-spring.xml` is configured with **`<keyValuePairAttributesIncluded>*</keyValuePairAttributesIncluded>`** so these key/value pairs arrive in Seq as queryable properties. (The older option `captureKeyValuePairAttributes=true` has the same effect but is deprecated since instrumentation 2.34.0 and logs a warning at startup.) Attribute names are PascalCase by convention (e.g. `MessageType`, `Body`).
- The application must call **`OpenTelemetryAppender.install(openTelemetry)`** at startup (with the `OpenTelemetry` bean); every service has a small `OpenTelemetryAppenderInstaller` component for it. Without that call, the appender is present but has no SDK to send to, and **nothing reaches Seq**. Events logged before the install are buffered (up to 1000) and sent afterwards.
- The `io.opentelemetry` logger writes to the console only, so the SDK's own export errors (e.g. while Seq is down) are not fed back into the failing exporter.
- **Console logging stays on**, so `docker logs` keeps working.

## Rationale
Four factors drove this choice:

1. **Simplicity**: Seq runs as a single Docker container with no additional components. The ELK stack requires at minimum three containers (Elasticsearch, Logstash, Kibana) with significant configuration overhead. Seq requires none of that.

2. **Demo-friendliness**: The solution is used in conference talks and presentations. Seq's clean, intuitive web UI at `http://localhost:5341` allows live log streaming and filtering to be demonstrated clearly to an audience without requiring explanation of complex tooling.

3. **Standards over a Seq-specific library**: OTLP is a vendor-neutral standard that Seq supports natively. No Seq-specific Java library (or GELF/JSON log shipping sidecar) is needed, and the same setup would work with any other OTLP backend (e.g. Grafana) if [TD5](../arc42/11-risks-and-technical-debt.md) ever leads to replacing Seq.

4. **Boot default stays the default**: Logback is what every Spring Boot developer already knows; the only addition is one appender. With the fluent API and `keyValuePairAttributesIncluded`, the structured properties that make Seq useful (e.g. `MessageType`, `Body` in the AuditlogService) are kept as attributes rather than flattened into the message text.

## Consequences

### Positive
- Single container to add to Docker Compose — minimal operational overhead.
- Logs from all services are visible and searchable in Seq, per `service.name`, via Seq's query language.
- The web UI is accessible and visually clear, making it effective for both development debugging and live demonstrations.
- The logging setup is standards-based and portable to other OTLP backends; no extra log-shipping component is needed.
- No cloud-provider dependency; fully self-contained in the local environment.

### Negative
- Seq is not as widely adopted in production environments as the ELK stack or cloud-native solutions, so the choice may not directly transfer to what developers encounter in their workplace.
- Seq's free tier has limitations (single user); production use of Seq requires a commercial licence.
- The setup has a non-obvious pitfall: forgetting `OpenTelemetryAppender.install(openTelemetry)` silently drops all logs for Seq. The AuditlogService provides the reference setup that all other services follow.
- SLF4J has no message templates with named properties: named properties must be added explicitly with `addKeyValue`, which is more verbose than a template-based logging API.
- The appender's version (an `-alpha` instrumentation release) is pinned by hand in every service pom and must be bumped together with Spring Boot, so that it stays aligned with the OpenTelemetry SDK version Boot manages.
- There is no automatic machine-name enrichment; a host attribute must be added explicitly if needed.

## Alternatives Considered
- **ELK Stack (Elasticsearch + Logstash + Kibana)**: Industry-standard but requires multiple containers, significant configuration, and is operationally heavy relative to the needs of this solution. Rejected in favour of simplicity.
- **Grafana + Loki**: Lightweight alternative, but requires more setup than Seq (Loki plus Grafana, with dashboards to configure) for the same demo experience. Rejected.
- **Cloud-native logging (Azure Monitor, Application Insights)**: Would introduce a cloud-provider dependency and require external accounts, making local development and offline demos impractical. Rejected.
- **A Seq-specific integration** (a custom Logback appender that posts Seq's CLEF format, or GELF through Seq's GELF input): Would also get logs into Seq, but means hand-written code or an extra Seq input to configure, and ties the services to Seq. Rejected in favour of OTLP, which Seq supports natively.
- **JSON console logs collected by a log shipper**: Keeps the services simple, but adds a container and configuration to the Compose stack. Rejected.
