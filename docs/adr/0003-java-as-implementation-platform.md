# ADR-0003: Java as the Implementation Platform

## Status
Accepted

## Date
2026-04-06

## Context
In a microservices architecture, each service is independently deployable and could in principle be implemented using any programming language or runtime — this polyglot capability is often cited as a benefit of the style. However, mixing languages and runtimes across services adds significant complexity in terms of tooling, build pipelines, developer onboarding, and shared library distribution.

The solution therefore needs a single implementation platform for all services — REST APIs, background workers, and the web frontend — and has to choose a language version, an application framework, a build tool, a project structure, and a way to share the messaging library ([ADR-0009](0009-infrastructure-messaging-abstraction.md)) between services. It also has to decide which of the many libraries in the Java ecosystem it takes a dependency on. The guiding principle: only take a dependency when it really pays off.

## Decision
- **Java 25 (LTS)** as the language and runtime (Eclipse Temurin images), used exclusively across all services.
- **Spring Boot 4.x** (Spring Framework 7) as the application framework for all services.
- **Maven** as the build tool, with **one `pom.xml` per service** and `spring-boot-starter-parent` as parent. There is **no multi-module reactor**: every service is an independent Maven project.
- **groupId and package root `nl.pitstop`**, e.g. `nl.pitstop.workshopmanagementapi`. Folders are kebab-case (`workshop-management-api/`).
- The messaging library is the Maven artifact **`nl.pitstop:pitstop-infrastructure-messaging`** (plain Java, no Spring). It is distributed through the **`pitstop-java-sdk-base`** Docker image, which runs `mvn install` for the library so it is in that image's local Maven repository; every service Dockerfile builds on top of that image. For local builds, `scripts/install-messaging-lib.sh` installs the library in the developer's `~/.m2`.
- Technology per concern:

| Concern | Technology |
|---|---|
| Web APIs and WebApp | Spring MVC (`spring-boot-starter-webmvc`) |
| Views | Thymeleaf |
| ORM (Customer, Vehicle, WorkshopManagementEventHandler) | Spring Data JPA + Flyway |
| Plain SQL (WorkshopManagementAPI, Invoice, Notification) | Spring `JdbcClient` |
| Messaging client | `com.rabbitmq:amqp-client` (wrapped by the messaging library) |
| JSON | Jackson 3 |
| Logging | Logback + OpenTelemetry appender, OTLP to Seq ([ADR-0008](0008-seq-for-centralized-logging.md)) |
| Resilience | Spring Framework 7 core `RetryTemplate` (WebApp) and a small hand-written `Retry` helper (startup retries) |
| Typed HTTP clients | Spring HTTP Interface clients on `RestClient` |
| API documentation | springdoc-openapi |
| Health checks | Spring Boot Actuator |
| Validation | Bean Validation |
| Mail | `spring-boot-starter-mail` |
| Unit tests | JUnit 5 + Mockito + AssertJ |
| UI tests | Playwright for Java |

- **Deliberately excluded libraries:**

| Library | Why not |
|---|---|
| Lombok | Generates code at compile time through annotation processing, which hides what the code does and complicates tooling. Records cover most of what Lombok would be used for (value types, DTOs, messages). |
| MapStruct / ModelMapper | Mapping libraries are excluded by convention; mapping code is written as static `createFrom(source)` factories on the target type, so it is visible and covered by tests. |
| Spring AMQP | Would replace, not implement, the messaging abstraction of [ADR-0009](0009-infrastructure-messaging-abstraction.md). Plain `amqp-client` keeps the library a thin abstraction that services use only through its interfaces. |
| Spring Retry | Superseded by the `RetryTemplate` in Spring Framework 7 core, which needs no extra dependency. |
| Resilience4j | Pitstop only needs retry + fallback (no circuit breaker). `RetryTemplate` and a try/catch cover that without a new library. |
| Thymeleaf Layout Dialect | A shared layout is achievable with plain Thymeleaf fragments; not worth a dependency for one layout. |
| Testcontainers | The test set consists of unit tests and a UI test; no test needs a containerized dependency yet. Can be introduced once integration tests are added. |

All library versions are managed by the Spring Boot 4 BOM (via `spring-boot-starter-parent`) where possible, and pinned explicitly otherwise.

## Rationale
- **A single platform** allows the solution to demonstrate architectural patterns at a high level of quality and idiomatic correctness, rather than spreading effort across multiple technology stacks where depth would be shallower. Developers can focus on the architectural patterns and design decisions without needing to context-switch between languages or runtimes.
- **Java 25** is the current LTS release, so it is supported for years, and it brings records, sealed interfaces, pattern-matching `switch` and virtual threads. These fit the design well: records for DTOs, messages and value objects, sealed interfaces + `switch` for the event dispatch of the event-sourced aggregate.
- **Spring Boot** is the de-facto standard application framework in the Java ecosystem. It covers every cross-cutting concern the services need (DI, configuration, lifecycle, web, health checks) with conventions most Java developers already know. Version 4 is the current major release and uses Jackson 3 and Spring Framework 7.
- **One pom per service, no reactor:** microservices must be autonomous (see [ADR-0001](0001-microservices-architecture.md)). A multi-module reactor build would couple the services' build and release lifecycle, and make it tempting to share code between them. Separate projects keep each service buildable on its own. `spring-boot-starter-parent` still gives every service the same, centrally managed dependency versions.
- **Distribution via the SDK base image** avoids the need to publish the library to a Maven repository, while every service still consumes the library as a normal, versioned dependency. The whole solution builds from source, without accounts or a repository server.
- **Few libraries:** each dependency is something to update, scan and understand. The excluded libraries either duplicate what Java or Spring already offer, or would replace a concept that Pitstop deliberately demonstrates itself.

## Consequences

### Positive
- All services are implemented with consistent quality and idiomatic Java/Spring patterns.
- A single JDK, toolchain and build system applies across the entire solution.
- Each service is an independent Maven project, buildable and deployable on its own.
- A small dependency footprint: everything outside the Spring Boot BOM is a conscious choice.

### Negative
- Does not demonstrate polyglot service implementation, which is a genuine option in real-world microservices systems, and may give the impression that a uniform technology stack is a requirement of microservices rather than a pragmatic choice.
- The messaging library must be rebuilt into the `pitstop-java-sdk-base` image (or installed locally with `scripts/install-messaging-lib.sh`) before a service build picks up a change.
- Without a reactor, dependency versions outside the Spring Boot BOM (e.g. springdoc, the OpenTelemetry appender) are pinned in each pom and must be kept in sync by hand.
- Small helpers (e.g. `Retry`, test-data primitives) are hand-written and, in the case of test utilities, copied per service.

## Alternatives Considered
- **Polyglot implementation**: Implementing individual services in other languages (e.g. Go, Node.js, Python) to demonstrate technology diversity. Would showcase a broader range of runtime options but would dilute the depth of implementation quality and complicate the solution without contributing to its core architectural teaching goals. Rejected.
- **Maven multi-module reactor**: One build for all services and the library, with shared plugin configuration. Rejected because it couples the build and release lifecycle of the services (see Rationale).
- **Publishing the messaging library to a Maven repository** (e.g. a hosted package registry): The conventional way to share a Java library, but it requires a repository server or an external account to run the demo. Rejected for now in favour of the SDK base image, so the solution builds from source without any external registry.
- **Spring AMQP instead of the custom messaging library**: Would remove most of the library code, but it replaces the abstraction that [ADR-0009](0009-infrastructure-messaging-abstraction.md) deliberately demonstrates. Rejected.
