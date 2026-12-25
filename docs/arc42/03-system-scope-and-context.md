# 3. System Scope and Context

## 3.1 Business Context

Pitstop is used by employees of the fictitious "PitStop" garage. There are no external system integrations besides a simulated print service (PrestoPrint) for invoices and a simulated email server (MailDev).

![Business Context](img/03-business-context.png)

*Diagram source: [diagrams/03-business-context.puml](diagrams/03-business-context.puml)*

| Actor / System     | Description |
|--------------------|-------------|
| **Garage Employee** | Uses the web application to manage customers, vehicles, and the workshop planning. |
| **MailDev**         | Simulated SMTP/POP3 server that captures all outbound emails (notifications and invoices). In production, this would be a real mail server. |
| **PrestoPrint**     | Fictitious external printing company. Invoices are emailed to them as HTML. Simulated via MailDev. |

## 3.2 Technical Context

![Technical Context](img/03-technical-context.png)

*Diagram source: [diagrams/03-technical-context.puml](diagrams/03-technical-context.puml)*

| Channel / Protocol | From → To | Description |
|--------------------|-----------|-------------|
| **HTTP/REST** | Browser → WebApp | User interaction via the Spring MVC + Thymeleaf frontend. |
| **HTTP/REST** | WebApp → APIs | Typed HTTP clients (Spring HTTP Interface clients on `RestClient`) call Customer, Vehicle, and Workshop Management APIs. No API gateway (see [ADR-0006](../adr/0006-no-api-gateway.md)). |
| **AMQP** | APIs → RabbitMQ → Services | Domain events are published to the RabbitMQ fanout exchange `Pitstop` and consumed by subscribing services (JSON in camelCase, see [ADR-0010](../adr/0010-message-wire-format.md)). |
| **TCP (PostgreSQL wire protocol)** | APIs / Services → PostgreSQL | Each service uses its own database on a shared PostgreSQL server (PostgreSQL JDBC driver `org.postgresql:postgresql`). |
| **SMTP** | Notification/Invoice Service → MailDev | Emails are sent via SMTP to the MailDev test server. |
| **HTTP (OTLP)** | All services → Seq | Structured log events are sent to the Seq log server via OTLP/HTTP (Logback + OpenTelemetry appender, see [ADR-0008](../adr/0008-seq-for-centralized-logging.md)). |

---
[← Back to arc42 index](arc42.md)
