# Pitstop

Pitstop is a microservices demo for a fictitious garage: customers bring in their cars, the workshop plans and finishes maintenance jobs, and the customers get reminders and invoices by e-mail. It shows DDD, CQRS, event sourcing, event-driven communication and eventual consistency in a setting that is small enough to read in an afternoon (a long one).

It is built with Java 25 LTS, Spring Boot 4 and Maven (one `pom.xml` per service), on RabbitMQ, SQL Server, MailDev and Seq, and runs locally with Docker Compose.

- **Architecture**: see the [arc42 documentation](../docs/arc42/arc42.md) and the [ADRs](../docs/adr/); the code conventions are in [docs/conventions.md](../docs/conventions.md).
- **Message contract**: the services exchange camelCase JSON messages over a single RabbitMQ fanout exchange, documented in the [message catalog](contracts/message-catalog.md).
- **Known issues**: behaviour that is known to be wrong or awkward is listed, with a suggested fix, in the [known-issues backlog](../docs/quirks-backlog.md); the code marks each one with its id (`// Known issue (Q7): ...`).

## Prerequisites

| Tool | Version | Used for |
|---|---|---|
| JDK | 25 (e.g. Eclipse Temurin) | Building and running services outside Docker |
| Maven | 3.9+ | Builds (`mvn`) |
| Docker | Docker Desktop or Engine with Compose v2 | Infrastructure and service containers |
| Node.js + pnpm | Node 26, pnpm 12 | WebApp front-end assets (only to run the WebApp outside Docker; the image builds them itself) |
| bash, curl, jq | any recent | The scripts in `scripts/` (jq ships with macOS 15+; otherwise `brew install jq`) |

On macOS with several JDKs installed, `scripts/install-messaging-lib.sh` picks JDK 25 by itself (via `/usr/libexec/java_home -v 25`). In your IDE and terminal, point `JAVA_HOME` to JDK 25.

## Folder layout

| Path | Contents |
|---|---|
| `docker-compose.yml` | Infrastructure plus all services |
| `docker-compose.local.yml` | Override that exposes the API ports 5000/5100/5200 on the host |
| `rabbitmq/rabbitmq.conf` | RabbitMQ configuration (demo user) |
| `docker/` | Base images: `java-sdk-base.Dockerfile` (JDK + Maven + messaging library) and `java-runtime-base.Dockerfile` (JRE + curl, non-root) |
| `scripts/` | Bash scripts to build, start, stop and test (see below) |
| `contracts/` | [Message catalog](contracts/message-catalog.md) and sample messages (`samples/*.json`) |
| `infrastructure-messaging/` | Shared messaging library `nl.pitstop:pitstop-infrastructure-messaging` (plain Java, RabbitMQ client) |
| `<service>/` | One Maven project per service (see the table below) |
| `.containerdata/` | Data of the infrastructure containers (git-ignored; delete it for a clean start) |

## Services

| Service | Folder | Port | Notes |
|---|---|---|---|
| AuditlogService | `auditlog-service/` | - | Worker on queue `Auditlog`; appends every message to a daily file (see below). |
| TimeService | `time-service/` | - | Publishes `DayHasPassed` 24 h after it started and every 24 h after that (known issue Q3: not at midnight). `pitstop.time.check-interval`/`day-length` (10s/1d; env `PITSTOP_TIME_CHECKINTERVAL`/`PITSTOP_TIME_DAYLENGTH`) shorten the day for tests. |
| CustomerManagementAPI | `customer-management-api/` | 5100 | `GET /api/customers[/{id}]`, `POST /api/customers` → 201 + `CustomerRegistered`; JPA + Flyway; `/hc`; Swagger UI at `/swagger`. |
| VehicleManagementAPI | `vehicle-management-api/` | 5000 | `GET /api/vehicles[/{licenseNumber}]`, `POST /api/vehicles` → 201 + `VehicleRegistered`, 400 with a text on an invalid license number; JPA + Flyway; `/hc`; Swagger UI at `/swagger` (UI label "CustomerManagement API - v1": known issue Q10) |
| WorkshopManagementEventHandler | `workshop-management-event-handler/` | - | Worker on queue `WorkshopManagement`; builds the `WorkshopManagement` read model (JPA + Flyway) that the WorkshopManagementAPI reads as refdata. Logs as `WorkshopManagementEventhandler` (known issue Q33) |
| WorkshopManagementAPI | `workshop-management-api/` | 5200 | Event-sourced `WorkshopPlanning` (event store `WorkshopManagementEventStore` on `JdbcClient`, optimistic concurrency); `GET/POST /api/workshopplanning/{date}[/jobs]`, `PUT .../jobs/{jobId}/finish`; refdata from the `WorkshopManagement` read DB; `/hc` checks both databases (DOWN until the EventHandler has created the read DB); Swagger UI at `/swagger`. |
| NotificationService | `notification-service/` | - | Worker on queue `Notifications`; `JdbcClient` (database `Notification`); on `DayHasPassed` mails reminders via MailDev |
| InvoiceService | `invoice-service/` | - | Worker on queue `Invoicing`; `JdbcClient` (database `Invoicing`); on `DayHasPassed` mails one HTML invoice per customer (inline banner) to the printing company via MailDev. Invoice HTML pinned byte-for-byte by golden files |
| WebApp | `web-app/` | 7005 | Spring MVC + Thymeleaf front-end (http://localhost:7005); calls the three APIs through HTTP Interface clients, with retries and an Offline view per area; front-end assets built with Vite/pnpm (see below); `/hc`. |
| UITest | `ui-test/` | - | End-to-end test with Playwright for Java: registers a customer and a vehicle, plans and finishes a job in the WebApp, and checks the job status. Runs headless Chromium against the running stack (see [Running the UI test](#running-the-ui-test)). |

The AuditlogService writes its files to `.containerdata/auditlog/<yyyy-MM-dd>-auditlog.txt` when it runs in Docker, and to `auditlog-service/auditlog/` when you run it locally with the `dev` profile (`mvn spring-boot:run`).

To run the WebApp outside Docker (`dev` profile: the APIs on `localhost:5100`/`5000`/`5200`, as exposed by `scripts/start-solution-with-local-apis.sh`):

```bash
docker compose stop webapp       # frees port 7005, if the stack runs
scripts/install-messaging-lib.sh # once; the WebApp's commands use the library's Command interface
cd web-app
pnpm install && pnpm build       # Vite → src/main/resources/static/dist (git-ignored; Maven does not run pnpm)
mvn spring-boot:run
```

Without `pnpm build` the pages still work, only `site.css` (spacing, table colors) is missing. Run `pnpm audit` after you change a front-end dependency.

## Running

All scripts can be started from any directory; they work relative to this folder.

| Script | What it does |
|---|---|
| `scripts/start-infra.sh` | Starts RabbitMQ, SQL Server, MailDev and Seq, and waits until they are up. Use this when you run services from your IDE |
| `scripts/install-messaging-lib.sh` | Builds, tests and installs the messaging library into your local `~/.m2` (needed for local service builds) |
| `scripts/rebuild-all-docker-images.sh [--no-cache]` | Builds the base images `pitstop-java-sdk-base:1.0` and `pitstop-java-runtime-base:1.0`, then all service images |
| `scripts/start-solution.sh` | Starts everything in the background and follows the logs (Ctrl+C stops following, not the containers) |
| `scripts/start-solution-with-local-apis.sh` | Starts everything in the foreground, with the APIs exposed on ports 5000/5100/5200 |
| `scripts/stop-and-remove-all-containers.sh` | Stops and removes the containers of this stack (only this stack) |
| `scripts/remove-unused-images.sh` | Removes dangling images left behind by rebuilds |
| `scripts/clear-databases.sql` | Empties all Pitstop tables (the header shows how to run it with `sqlcmd`) |

A typical first run:

```bash
scripts/rebuild-all-docker-images.sh
scripts/start-solution.sh
```

Then open the WebApp at http://localhost:7005.

### Infrastructure

| Component | URL / address | Credentials |
|---|---|---|
| RabbitMQ management UI | http://localhost:15672 (AMQP on `localhost:5672`) | `rabbitmquser` / see `rabbitmq/rabbitmq.conf` |
| Seq (logs) | http://localhost:5341 | none |
| MailDev (sent mail) | http://localhost:4000 (SMTP on `localhost:25`) | none |
| SQL Server | `localhost,1434` (JDBC: `jdbc:sqlserver://localhost:1434;encrypt=true;trustServerCertificate=true`) | `sa` / see `docker-compose.yml` |

> [!NOTE]
> The demo credentials (SQL Server SA password, RabbitMQ user) are inline in the configuration and compose files, on purpose. That is fine for a local demo and wrong for anything else. Moving them out (e.g. to an `.env` file or a secret store) is backlog item **B2** in the [known-issues backlog](../docs/quirks-backlog.md).

### Running the UI test

The UI test (`ui-test/`) drives the WebApp in a browser, so it needs the whole stack running (`scripts/start-solution.sh`). Before each run it empties all Pitstop tables (as `scripts/clear-databases.sql` does), so **don't run it against data you want to keep**.

```bash
cd ui-test
mvn exec:java@install-browsers   # once (and after a Playwright upgrade): installs Chromium for Playwright
mvn test -Dgroups=e2e            # the scenario; a plain "mvn test" runs only the offline guard tests
```

It runs headless by default. To watch it, or to use an installed browser (e.g. Microsoft Edge), add `-Dpitstop.uitest.headless=false -Dpitstop.uitest.browser-channel=msedge`. The start URL and the SQL connection can be overridden too (see `ui-test/src/test/java/nl/pitstop/uitest/TestConstants.java`).

## Verifying a single service without its peers

Every service depends only on the [message catalog](contracts/message-catalog.md), never on a running peer. Two scripts use the RabbitMQ management API to stand in for the missing services:

- `scripts/publish-test-message.sh <MessageType>` publishes `contracts/samples/<MessageType>.json` with a fresh `messageId` to the `Pitstop` exchange, exactly as a producer would (header `MessageType`, content type `application/json`). It prints `routed=true` when at least one queue received it.
- `scripts/peek-queue.sh <queue> [count]` shows the messages in a queue (headers and pretty-printed payload) and puts them back, so you can check what a producer emitted.

```mermaid
flowchart LR
  P[publish-test-message.sh<br/>sample JSON] -->|management API| X{{"Pitstop exchange<br/>(fanout)"}}
  S[Producing service] -->|AMQP| X
  X --> Q1[Auditlog queue]
  X --> Q2[Notifications queue]
  X --> Q3[Invoicing queue]
  X --> Q4[WorkshopManagement queue]
  Q1 --> C[Consuming service]
  Q3 -.->|peek, requeue| K[peek-queue.sh]
```

Example: check that the InvoiceService processes a customer registration.

```bash
scripts/start-infra.sh
# start the InvoiceService (IDE or container); it declares the exchange and its queue
scripts/publish-test-message.sh CustomerRegistered
# check the service logs in Seq (http://localhost:5341)
```

Example: check what the CustomerManagementAPI publishes, with no consumer running.

```bash
# start the InvoiceService once so it declares its Invoicing queue, then stop it;
# with the CustomerManagementAPI running (port 5100 is exposed by start-solution-with-local-apis.sh):
curl -X POST http://localhost:5100/api/customers -H "Content-Type: application/json" -d @contracts/samples/commands/RegisterCustomer.json
scripts/peek-queue.sh Invoicing
```

Notes:

- The `Pitstop` exchange and the queues are declared by the services at startup. On a fresh RabbitMQ the publish script reports that the exchange does not exist; start any service once (or create a fanout, durable exchange `Pitstop` in the RabbitMQ UI).
- A message published while no queue is bound is dropped (`routed=false`).
- Peeking marks the messages as redelivered; that is harmless for the services.
- The scripts default to the demo credentials; override them with `RABBITMQ_API_URL`, `RABBITMQ_USER` and `RABBITMQ_PASSWORD`. `SAMPLES_DIR` points the publish script at another folder with samples.

## Documentation

- [arc42 architecture documentation](../docs/arc42/arc42.md)
- [Architecture decision records](../docs/adr/)
- [Code conventions](../docs/conventions.md)
- [Known-issues backlog](../docs/quirks-backlog.md)
- [Message catalog](contracts/message-catalog.md)
