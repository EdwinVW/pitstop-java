# Coding conventions

The practical rules for everyone who works on a Pitstop service. They follow from the decisions in the [ADRs](adr/) (mainly [ADR-0003](adr/0003-java-as-implementation-platform.md), [ADR-0008](adr/0008-seq-for-centralized-logging.md) and [ADR-0010](adr/0010-message-wire-format.md)).

## Contents

1. [Toolchain](#1-toolchain)
2. [Naming](#2-naming)
3. [groupId, artifactId and packages](#3-groupid-artifactid-and-packages)
4. [Project layout per service](#4-project-layout-per-service)
5. [Configuration](#5-configuration)
6. [Database access](#6-database-access)
7. [Health checks](#7-health-checks)
8. [Logging](#8-logging)
9. [JSON (Jackson 3)](#9-json-jackson-3)
10. [Code style](#10-code-style)
11. [HTTP routes](#11-http-routes)
12. [Dockerfile pattern](#12-dockerfile-pattern)
13. [Testing](#13-testing)
14. [Golden files for byte-exact output](#14-golden-files-for-byte-exact-output)

## 1. Toolchain

| Tool | Version | Notes |
|---|---|---|
| JDK | **25** | Builds **must** run on JDK 25. If more JDKs are installed, select it explicitly. On macOS: `export JAVA_HOME=$(/usr/libexec/java_home -v 25)` (check with `mvn -v`, which prints the Java version Maven uses). |
| Maven | 3.9+ | One `pom.xml` per service, `spring-boot-starter-parent` as parent. No multi-module reactor. |
| Docker | recent, with Compose v2 | Images build on `pitstop-java-sdk-base:1.0` and `pitstop-java-runtime-base:1.0` (`scripts/rebuild-all-docker-images.sh`). |
| Node.js + pnpm | Node 26, pnpm 12 (the versions the WebApp's Dockerfile uses) | Only for the WebApp front-end assets (Vite). Commit `pnpm-lock.yaml`; Docker installs with `--frozen-lockfile`. Run `pnpm audit` after every dependency change, locally (or as a CI step once there is CI), **not** in the image build: a newly published advisory would otherwise break image builds without any code change (accepted 2026-11-26). Maven never runs pnpm (no frontend plugin): run `pnpm install && pnpm build` before `mvn spring-boot:run`/`mvn package`. |

The shared messaging library must be in your local Maven repository before you build a service outside Docker: run `scripts/install-messaging-lib.sh` once, and again after every change to `infrastructure-messaging/`.

## 2. Naming

Standard Java naming conventions apply.

| Element | Convention | Example |
|---|---|---|
| Classes, records, interfaces, enums | `PascalCase` | `WorkshopPlanning`, `MaintenanceJobPlanned` |
| Interfaces | No `I` prefix; the implementation is named after its technology | `MessagePublisher`, implemented by `RabbitMqMessagePublisher` |
| Methods | `camelCase`, no `Async` suffix | `handleMessage` |
| Fields, parameters, local variables | `camelCase` | `messagePublisher` |
| Constants (`static final`) | `UPPER_SNAKE_CASE` | `HOURLY_RATE`, `CONNECT_RETRIES` |
| Logger | `private static final Logger log` (the one exception to the constant rule, as is common in Java) | `LoggerFactory.getLogger(AuditLogWorker.class)` |
| Acronyms | Written as a word | `RabbitMqSettings`, `SmtpEmailNotifier`, `CustomerDto` |
| Packages | All lowercase, no underscores or dashes | `nl.pitstop.workshopmanagementapi` |
| Maven project folders | `kebab-case` | `workshop-management-api/` |

Use the **domain names** (`WorkshopPlanning`, `MaintenanceJob`, `RegisterCustomer`, ...) and the **service names** (`CustomerManagementAPI`, `AuditlogService`, ...): they appear in messages, logs (`service.name`), database names and documentation.

### Deliberate deviation: no `_name` for private fields

The owner's general coding guideline uses `_name` for private fields and `name` for parameters and locals. **This code base does not**: private fields are plain `camelCase`, and a constructor assigns them with `this.name = name`.

```java
public class InvoiceWorker {
    private final MessageHandler messageHandler;

    public InvoiceWorker(MessageHandler messageHandler) {
        this.messageHandler = messageHandler;
    }
}
```

Why:

- **Idiomatic Java**: virtually all Java code, including the JDK and Spring, uses `camelCase` fields with `this.`; a leading underscore is uncommon in Java.
- **Tooling**: Java tools assume the standard convention. IDE code generation (constructors, getters, `equals`), static analysis (Checkstyle, Sonar) and frameworks that derive names from fields (JPA, Jackson, Bean Validation) all expect plain `camelCase`. Record components become accessor methods (`name()`), which would read as `_name()`.
- **Readability for Java developers**: Pitstop is a reference implementation for Java developers; unidiomatic code distracts from the architecture it demonstrates.

The disambiguation that `_name` would give comes from `this.` (constructors and setters), and from `final` fields that can only be assigned in the constructor.

## 3. groupId, artifactId and packages

- **groupId**: `nl.pitstop` for every project.
- **artifactId**: the project folder name, e.g. `nl.pitstop:workshop-management-api`. Exception: the messaging library is `nl.pitstop:pitstop-infrastructure-messaging` (folder `infrastructure-messaging/`).
- **Package root**: `nl.pitstop.<servicename>` with the service name in lowercase, e.g. `nl.pitstop.customermanagementapi`, `nl.pitstop.auditlogservice`, `nl.pitstop.workshopmanagementeventhandler`. The messaging library uses `nl.pitstop.infrastructure.messaging`.
- **Sub-packages** are lowercase and named after their role: `controllers`, `commands`, `events`, `model`, `repositories`, `dataaccess`, `domain` (with `domain.core`, `domain.entities`, ...), `dtos`, `notificationchannels`. Spring `@Configuration` classes go to the root package or a `configuration` package. There is no `mappers` package: mapping lives in `createFrom` factories (section 10).
- The class with `main` (`@SpringBootApplication`) lives in the package root, so component scanning covers the whole service.

## 4. Project layout per service

```
<service-folder>/                      e.g. customer-management-api/
  pom.xml                              parent: spring-boot-starter-parent; groupId nl.pitstop
  Dockerfile                           see "Dockerfile pattern"
  .dockerignore                        at least target/
  src/main/java/nl/pitstop/<service>/  application code
  src/main/resources/
    application.yml                    shared settings + defaults
    application-dev.yml                local development (localhost)
    application-prod.yml               Docker Compose (container host names)
    logback-spring.xml                 verbatim copy (section 8)
    db/migration/V1__initial.sql       Flyway (JPA services only)
  src/test/java/nl/pitstop/<service>/  unit tests (+ a copy of TestDataPrimitives where needed)
```

Unit tests live in the service itself (`src/test/java`).

**Build output is not committed.** `target/`, `node_modules/` and the WebApp's Vite output `src/main/resources/static/dist/` are git-ignored (in the service's own `.gitignore` where the root one does not cover them) and excluded from the Docker build context (`.dockerignore`), so the image always builds them from the sources.

## 5. Configuration

- **Profiles** per environment:
  - `application.yml` sets `spring.application.name` to the **service name** (e.g. `CustomerManagementAPI`), which is also the `service.name` in Seq, and `spring.profiles.default: dev`.
  - Workers (no web server) also set `spring.main.keep-alive: true`.
  - `application-dev.yml`: localhost, PostgreSQL on port **5433**, Seq on `localhost:5341`.
  - `application-prod.yml`: the Compose host names `postgres` (port 5432), `rabbitmq` and `logserver`.
  - Docker Compose sets `SPRING_PROFILES_ACTIVE=prod`.
- **Own settings** live under the `pitstop` prefix in kebab-case, e.g. `pitstop.rabbitmq-publisher.*`, `pitstop.rabbitmq-handler.*`, `pitstop.email.*`, `pitstop.time.check-interval`. A service's own settings are records annotated with `@ConfigurationProperties("pitstop.x")`, picked up by `@ConfigurationPropertiesScan` on the application class.
- **`RabbitMqSettings` is bound with the `Binder`**, not with `@ConfigurationProperties`: the record lives in the Spring-free messaging library (so it cannot carry the annotation), and `@ConfigurationProperties` on a `@Bean` method binds through setters, which a record does not have. `Binder` binds through the constructor, with the same relaxed binding and environment overrides:
  ```java
  @Bean
  RabbitMqSettings rabbitMqHandlerSettings(Environment environment) {
      // bindOrCreate: a missing section gives defaults only, so validate() names every missing setting
      return Binder.get(environment).bindOrCreate("pitstop.rabbitmq-handler", RabbitMqSettings.class);
  }
  ```
- **Environment variables** override settings through Spring's relaxed binding: dots become underscores, dashes are removed, all uppercase. `PITSTOP_RABBITMQPUBLISHER_HOST` sets `pitstop.rabbitmq-publisher.host`.
- **Database names**: `CustomerManagement`, `VehicleManagement`, `WorkshopManagement`, `WorkshopManagementEventStore`, `Notification`, `Invoicing`.
- **Secrets**: the demo credentials (PostgreSQL user `postgres` and its password, `rabbitmquser`) stay inline in the config files and in `docker-compose.yml`, on purpose for the demo. They are not externalized yet.

## 6. Database access

- **JDBC URL format**:
  ```
  jdbc:postgresql://<host>:<port>/<database>
  ```
  e.g. `jdbc:postgresql://localhost:5433/CustomerManagement` (dev) or `jdbc:postgresql://postgres:5432/CustomerManagement` (prod). The database name is case-sensitive.
- **Creating the database**: PostgreSQL has no `CREATE DATABASE IF NOT EXISTS`. Connect to the `postgres` maintenance database (derive its URL by replacing only the database part of the URL), check `pg_database`, run `CREATE DATABASE "<Name>"` (quoted, so the PascalCase name stays), and ignore SQLState `42P04`/`23505` from a concurrent create. Every service owns its copy of this code (`DatabaseInitializer`/`DbInitializer` in the JPA services, `PostgresDatabaseCreator` in the `JdbcClient` services).
- **Names**: tables and columns are unquoted PascalCase everywhere (DDL, `@Table`/`@Column`, SQL), so PostgreSQL stores them in lowercase (`customer`, `customerid`). Never quote a table or column name.
- **JPA services** (Customer, Vehicle, WorkshopManagementEventHandler): Spring Data JPA + Flyway, `spring.jpa.hibernate.ddl-auto=validate`, `spring.jpa.open-in-view=false`. The database itself is created (with retry) in a `FlywayMigrationStrategy` before Flyway migrates.
  - Map tables and columns with explicit PascalCase names (`@Table(name = "Customer")`, `@Column(name = "CustomerId")`) and use `PhysicalNamingStrategyStandardImpl`, so Hibernate does not rename them to snake_case. Hibernate doesn't quote them, so they match the lowercase names of the schema.
  - Column types in the migrations: `varchar(n)` for keys, `text` for other strings, `uuid` for `UUID`, `timestamp` for `LocalDateTime`.
  - **Entities with client-assigned ids implement `Persistable<ID>`** (a `@Transient boolean isNew = true`, reset in `@PostLoad`/`@PostPersist`; the EventHandler has a reusable `AssignedIdEntity` base class). Without it, Spring Data's `save` sees a non-null id and calls `merge`, which turns the insert of a duplicate key into a silent UPDATE instead of a key violation. Mark `getId()`/`isNew()` with `@JsonIgnore` when the entity is returned as JSON.
  - **Look up by a client-assigned key with a derived `findBy<Key>` query, not `findById`**, whenever the entity is returned to the client: `Optional<Customer> findByCustomerId(String customerId)`. `findById` (`EntityManager.find`) fills the key of the returned entity with the *requested* value instead of the stored one; a derived query reads the key from the row. PostgreSQL compares case-sensitively, so values used in lookups must be normalized before they are stored (license numbers are upper-cased).
  - **Use `saveAndFlush`** where a key violation must be handled inside a `try`: the flush runs the SQL in the repository call, so a key violation arrives as `DataIntegrityViolationException` inside the `try` (and not later, at commit).
  - Workers wrap each message's database work in one transaction (`TransactionOperations.executeWithoutResult`).
- **More than one DataSource** (the WorkshopManagementAPI: event store + read model): Boot auto-configures only one, so build them yourself from a settings record per connection with `url`, `username` and `password` (a JDBC URL does not carry credentials), under `pitstop.connection-strings.<name>.*`. The URL goes in the profile files, the credentials in `application.yml`. The environment variables follow relaxed binding: `PITSTOP_CONNECTIONSTRINGS_EVENTSTORE_URL`, `PITSTOP_CONNECTIONSTRINGS_WORKSHOPMANAGEMENT_URL`, plus `_USERNAME` / `_PASSWORD`. Give each `HikariDataSource` a pool name, inject them with `@Qualifier`, and create a `JdbcClient` per repository; with two DataSources and none `@Primary`, Boot's single-DataSource auto-configurations back off, and the health endpoint checks both.
- **`JdbcClient` services** (WorkshopManagementAPI, Invoice, Notification): create the database and tables in code, with retry (`CREATE TABLE IF NOT EXISTS`). SQL uses `:Name` parameters, bound explicitly with `.param("Name", value)`; `insert into`/`delete from` (PostgreSQL requires `into` and `from`), `true`/`false` for `boolean` columns.
- **Transactions**: PostgreSQL aborts a transaction after an error. Never catch a database error and continue in the same transaction; roll back first.

## 7. Health checks

- Spring Boot Actuator, with only the `health` endpoint exposed, mapped to **`/hc`**:
  ```yaml
  management:
    endpoints:
      web:
        base-path: /
        exposure:
          include: health
        path-mapping:
          health: hc
  ```
- Services with a database get a DB health indicator automatically (WorkshopManagementAPI has two DataSources, so two indicators).
- Docker `HEALTHCHECK` with `curl -f http://localhost:<port>/hc` (the runtime base image ships `curl`).

## 8. Logging

- Log through **SLF4J** (`org.slf4j.Logger`); Logback is the backend. Never use `System.out`.
- Logs go to the console and, via the OpenTelemetry Logback appender, over OTLP/HTTP to Seq: `http://logserver/ingest/otlp/v1/logs` (prod) and `http://localhost:5341/ingest/otlp/v1/logs` (dev). See [ADR-0008](adr/0008-seq-for-centralized-logging.md).
- **Dependencies:** `spring-boot-opentelemetry` + `io.opentelemetry:opentelemetry-exporter-otlp` (Boot BOM versions) and `io.opentelemetry.instrumentation:opentelemetry-logback-appender-1.0`, pinned in the pom property `opentelemetry-instrumentation.version` (`2.34.0-alpha` for Boot 4.2.0; bump it together with Boot so it matches the SDK version Boot manages). **Not** `spring-boot-starter-opentelemetry`: it adds metrics and tracing exporters for a collector Pitstop does not have.
- **Properties:** `management.opentelemetry.logging.export.otlp.transport: http` (in `application.yml`) and `management.opentelemetry.logging.export.otlp.endpoint` (per profile). Do not use the deprecated Boot 3 names `management.otlp.logging.*`.
- **`logback-spring.xml`** is copied verbatim from the reference service: Boot's console appender plus the `OpenTelemetryAppender` with **`<keyValuePairAttributesIncluded>*</keyValuePairAttributesIncluded>`** (the successor of the deprecated `captureKeyValuePairAttributes=true`), and the `io.opentelemetry` logger on the console only.
- **`OpenTelemetryAppender.install(openTelemetry)` is required** at startup: copy the `OpenTelemetryAppenderInstaller` component verbatim (only the package changes). Without it, nothing reaches Seq (and nothing tells you so).
- `service.name` comes from `spring.application.name` (see section 5). In a Seq filter it is `@Resource.service.name`.
- **Structured properties** use the fluent API (picked up by `keyValuePairAttributesIncluded`). Property names are PascalCase:
  ```java
  log.atInfo()
     .addKeyValue("MessageType", messageType)
     .addKeyValue("Body", body)
     .log("{} - {}", messageType, body);
  ```
- Plain `log.info("... {}", value)` is fine where no named properties are needed.
- The AuditlogService contains the reference logging setup; copy it.

## 9. JSON (Jackson 3)

Spring Boot 4 uses **Jackson 3**:

- Packages moved from `com.fasterxml.jackson.*` to **`tools.jackson.*`** (e.g. `tools.jackson.databind.json.JsonMapper`). The **annotations stay** in `com.fasterxml.jackson.annotation` (e.g. `@JsonProperty`, `@JsonIgnore`).
- Build mappers with `JsonMapper.builder()...build()`; mappers are immutable.
- Java time types (`LocalDateTime`, ...) are supported out of the box; no extra module.
- Jackson 3 exceptions are unchecked (`JacksonException` extends `RuntimeException`).
- Messages are (de)serialized with the shared `MessageSerializer` of the messaging library (unknown properties ignored, ISO dates). No `@JsonTypeInfo`: consumers switch on the `MessageType` header and read the body into their own record. The wire format is defined in `src/contracts/message-catalog.md`.

## 10. Code style

- **Dependency injection**: constructor injection only, into `final` fields. No field injection (`@Autowired` on fields).
- **Time**: code that reads the clock gets an injected `java.time.Clock` and calls `LocalDateTime.now(clock)`. The application class declares `@Bean Clock clock() { return Clock.systemDefaultZone(); }`; tests pass `Clock.fixed(...)` or their own clock.
- **Records** for messages (events/commands), DTOs, view models where possible, settings (`@ConfigurationProperties`) and value objects (`Timeslot`, `LicenseNumber`, with validation in the compact constructor).
- **Classes** for JPA entities (JPA needs a no-arg constructor and mutable state) and for aggregates/entities with behavior.
- **Mapping**: static `createFrom(source)` factories on the **target** type, no mapping libraries.
  ```java
  public record Customer(String customerId, String name, String telephoneNumber) {
      public static Customer createFrom(CustomerRegistered event) {
          return new Customer(event.customerId(), event.name(), event.telephoneNumber());
      }
  }
  ```
- **Comments where it counts**: explain choices, and mark known issues. Every known issue gets a comment with its backlog id:
  ```java
  // Known issue: the invoice is mailed first and stored afterwards, without a transaction.
  ```
- **SOLID, but not at all cost**: when a principle is broken on purpose, say why in a comment.
- **No Lombok, no MapStruct**, and no other libraries outside the approved list in ADR-0003 without asking first.
- Blocking code; no reactive types (`Mono`/`Flux`) and no `CompletableFuture` chains.
- Formatting follows `.editorconfig` (4 spaces for Java/XML, 2 for YAML/JSON/JS/CSS/HTML, LF, UTF-8).

## 11. HTTP routes

- **Routes are lowercase**: `/api/customers`, `/api/vehicles`, `/api/workshopplanning`, `/api/refdata`. Spring MVC matching is **case-sensitive**, so map exactly the lowercase form the WebApp calls.
- **The WebApp's MVC routes are lowercase too** (`/customermanagement/details/{id}`), and so are the links it generates. Query-string and form-field names are matched case-sensitively, so use the exact names the pages send (`planningDate`, `Customer.Name`).
- Status codes: 201 + `Location` header, 404, and 409 with `{ "errorMessage": ... }`; some error paths still return a 500.
- Swagger UI at `/swagger` (springdoc), static `index.html` at `/`.

## 12. Dockerfile pattern

```dockerfile
# Build stage: JDK 25 + Maven, with the messaging library in the local Maven repository.
FROM pitstop-java-sdk-base:1.0 AS build
WORKDIR /build/app
COPY pom.xml .
RUN mvn -B dependency:go-offline
COPY src ./src
RUN mvn -B package -DskipTests

# Runtime stage: JRE 25 + curl, non-root user, JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=75.
FROM pitstop-java-runtime-base:1.0
COPY --from=build /build/app/target/*.jar app.jar
EXPOSE 5100
HEALTHCHECK --interval=30s --timeout=3s --retries=1 CMD curl --silent --fail http://localhost:5100/hc || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]
```

- `COPY pom.xml` + `dependency:go-offline` before `COPY src`, so dependencies are cached in their own layer.
- Workers have no `EXPOSE`/`HEALTHCHECK`.
- The runtime image runs as the non-root user `pitstop` (uid 10001). A directory a volume is mounted on must exist in the image and belong to that user (`RUN mkdir -p <dir>` in the runtime stage, which runs as `pitstop`), otherwise Docker creates it as root and the service cannot write.
- The build context is the service folder; add a `.dockerignore` with at least `target/`.
- The WebApp adds a Node.js + pnpm stage (`node:26-slim`, `pnpm install --frozen-lockfile`, `pnpm build`) before the Maven stage, and copies its `static/dist` output into the Maven build.
- The image tag is `pitstop-java/<service>:1.0` (e.g. `pitstop-java/customermanagementapi:1.0`).

## 13. Testing

- **JUnit 5** (Jupiter) + **Mockito** + **AssertJ**, via `spring-boot-starter-test` in the services; the messaging library and `ui-test/` use them directly.
- Test method names follow the pattern `methodUnderTest_Scenario_ExpectedResult`, e.g. `overlapsWith_PartialOverlapLeft_ReturnsTrue()`. (Underscores in test method names are an accepted exception to the Java method naming rule.)
- Unit tests are plain unit tests: no Spring context (`@SpringBootTest`) unless the test really needs one.
- **`TestDataPrimitives`** (the random test-data helper) is **copied** into the test tree of every service that needs it, in its own package (e.g. `nl.pitstop.invoiceservice.testutils`). There is no shared test library: that would couple the services' builds. Test-data builders live in the service that uses them.
- AssertJ for assertions (`assertThat(...)`), Mockito for test doubles (`mock`, `when`, `verify`). In `@WebMvcTest` slice tests, use `@MockitoBean` (test dependency `spring-boot-starter-webmvc-test` in Boot 4).
- **Load Mockito as a Java agent.** On JDK 25, Mockito's inline mock maker attaches itself dynamically, which prints warnings and will stop working in a future JDK. Every pom with Mockito tests therefore resolves the Mockito jar path with the `maven-dependency-plugin` and passes it to surefire (as in `infrastructure-messaging/pom.xml`):
  ```xml
  <plugin>
      <!-- Sets the property org.mockito:mockito-core:jar to the jar's path. -->
      <groupId>org.apache.maven.plugins</groupId>
      <artifactId>maven-dependency-plugin</artifactId>
      <executions>
          <execution>
              <goals>
                  <goal>properties</goal>
              </goals>
          </execution>
      </executions>
  </plugin>
  <plugin>
      <groupId>org.apache.maven.plugins</groupId>
      <artifactId>maven-surefire-plugin</artifactId>
      <configuration>
          <argLine>-javaagent:${org.mockito:mockito-core:jar}</argLine>
      </configuration>
  </plugin>
  ```
  (Use `@{argLine} -javaagent:...` only when another plugin, such as JaCoCo, sets `argLine`; otherwise the literal `@{argLine}` breaks the forked JVM.)
- Run `mvn test` (on JDK 25) before you push; keep the build green.
- The end-to-end UI test (`ui-test/`, Playwright for Java) is tagged `e2e` and runs against a running stack: `mvn test -Dgroups=e2e`.

## 14. Golden files for byte-exact output

Where output must be exact (mail bodies, generated HTML, formatted amounts), pin it with a **golden file** instead of a handful of `contains` assertions:

1. Run the scenario once with a fixed `Clock` and fakes for the dependencies (repository, mail sender), review the output carefully, and commit it in the service's `src/test/resources/golden/`.
2. Write a test that runs the same scenario and compares its output with the golden file **byte for byte** (`assertThat(actual).isEqualTo(Files.readString(...))`). Include the awkward cases in the scenario: `null` values, non-ASCII text, characters that are special in the output format.
3. When the output changes on purpose, regenerate the golden file and review the diff in the pull request.

The InvoiceService is the example (`InvoiceWorkerOutputTests` with the invoice mail bodies in `src/test/resources/golden/`).
