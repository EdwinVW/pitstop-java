# Porting guide: C# / .NET → Java / Spring Boot

How to translate the .NET Pitstop code into the Java port. Start with the general mapping table, then use the recipe for the kind of service you are porting. The rules that apply to all code (naming, layout, configuration, logging, testing) are in [conventions.md](conventions.md); known bugs that are ported on purpose are in the [quirks backlog](quirks-backlog.md).

The recipes are written by the phase that first needs them, so the next service can follow a proven path:

| Recipe | Written in | Reference service |
|---|---|---|
| [Worker recipe](#worker-recipe) | Phase 1, with additions from Phases 2, 5, 7 and 8 | AuditlogService (+ WorkshopManagementEventHandler for JPA, NotificationService and InvoiceService for `JdbcClient` and mail, TimeService for scheduling) |
| [REST API recipe](#rest-api-recipe) | Phase 3, with additions from Phases 4 and 6c | CustomerManagementAPI (+ VehicleManagementAPI) |
| [Event-sourcing recipe](#event-sourcing-recipe) | Phases 6a (domain) and 6b/6c (persistence, controllers) | WorkshopManagementAPI |
| [WebApp recipe](#webapp-recipe) | Phase 9 | WebApp |
| [UI test recipe](#ui-test-recipe) | Phase 10 | ui-test |

## General mapping

### Platform and hosting

| .NET | Java port | Notes |
|---|---|---|
| .NET 10 / C# | Java 25 / Spring Boot 4 (Spring Framework 7) | [ADR-0011](adr/0011-java-as-implementation-platform.md) |
| `.csproj` + `Directory.Packages.props` | `pom.xml` per service with `spring-boot-starter-parent` | The parent manages the versions centrally, like `Directory.Packages.props`. No reactor. |
| NuGet package `Pitstop.Infrastructure.Messaging` | Maven artifact `nl.pitstop:pitstop-infrastructure-messaging` | Installed into `pitstop-java-sdk-base`; locally `scripts/install-messaging-lib.sh`. |
| Generic Host (`Host.CreateDefaultBuilder`) | Spring Boot application (`@SpringBootApplication` + `SpringApplication.run`) | A worker is a non-web Boot app (`spring-boot-starter` only, no web starter). |
| `WebApplication.CreateBuilder` (ASP.NET Core) | Spring Boot application with `spring-boot-starter-webmvc` | Embedded Tomcat; the port is `server.port`. |
| `IHostedService` (`StartAsync`/`StopAsync`) | `SmartLifecycle` (`start`/`stop`/`isRunning`) | Starts after all beans are created, stops on shutdown. `ApplicationRunner` is an alternative for run-once work, but `SmartLifecycle` has the matching stop hook. |
| `UseConsoleLifetime()` | Default | Boot handles SIGTERM / Ctrl+C with a graceful shutdown. |

### Configuration and dependency injection

| .NET | Java port | Notes |
|---|---|---|
| `appsettings.json` | `application.yml` | |
| `appsettings.Development.json` / `appsettings.Production.json` | `application-dev.yml` / `application-prod.yml` | `spring.profiles.default: dev`; Compose sets `SPRING_PROFILES_ACTIVE=prod`. |
| `ASPNETCORE_ENVIRONMENT` / `DOTNET_ENVIRONMENT` | `SPRING_PROFILES_ACTIVE` | |
| Env var `Section__Key` | Env var `PITSTOP_SECTION_KEY` (relaxed binding) | e.g. `RabbitMQPublisher__Host` → `PITSTOP_RABBITMQPUBLISHER_HOST` for `pitstop.rabbitmq-publisher.host`. |
| `config.GetSection("X")["Key"]`, `IOptions<T>`, `services.Configure<T>()` | `@ConfigurationProperties("pitstop.x")` on a record, enabled with `@EnableConfigurationProperties` or `@ConfigurationPropertiesScan` | Bind to a record; validate in the compact constructor or with Bean Validation (`@Validated`). |
| `config.GetConnectionString("X")` | `spring.datasource.url` (one DataSource) or own properties + manually built DataSources (two DataSources) | See [conventions: database access](conventions.md#6-database-access). |
| `services.AddTransient/AddScoped/AddSingleton<I, T>()` | `@Component` / `@Service` / `@Repository` on the class, or a `@Bean` method in a `@Configuration` class | Spring beans are **singletons** by default. A factory lambda (`services.AddTransient<I>(sp => new T(...))`) becomes a `@Bean` method. |
| Transient lifetime | Singleton (default) | The .NET transient registrations (e.g. a repository that initializes its DB in the constructor) become singletons; this fixes quirk Q9 as a side effect. Use `@Scope("prototype")` only if per-use instances are really needed. |
| Constructor injection | Constructor injection | Identical. With a single constructor, no `@Autowired` is needed. |

### Web APIs

| .NET | Java port | Notes |
|---|---|---|
| ASP.NET Core MVC `Controller` / `ControllerBase` | `@RestController` | |
| `[Route("/api/[controller]")]` | `@RequestMapping("/api/customers")` | **Spring matching is case-sensitive**, ASP.NET's is not: use the lowercase routes the WebApp calls (quirk Q18). |
| `[HttpGet]`, `[HttpPost]`, `[HttpPut]` + `[Route("{id}")]` | `@GetMapping("/{id}")`, `@PostMapping`, `@PutMapping` | |
| Route parameter `DateTime planningDate` | `@PathVariable @DateTimeFormat(iso = DATE) LocalDate planningDate` (or `LocalDateTime`) | Check the format the WebApp sends (`yyyy-MM-dd`). |
| `[FromBody] T command` | `@RequestBody T command` (+ `@Valid` when validated) | |
| `IActionResult`: `Ok(x)`, `NotFound()`, `BadRequest()`, `StatusCode(409, x)` | `ResponseEntity`: `ok(x)`, `notFound().build()`, `badRequest().build()`, `status(409).body(x)` | |
| `CreatedAtRoute("GetById", new { id }, x)` | `ResponseEntity.created(uri).body(x)` with `ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(id).toUri()` | Keep the `Location` header. |
| `ModelState.IsValid` | An `@ExceptionHandler(HttpMessageNotReadableException.class)` for unreadable bodies; `@Valid` + `BindingResult` only where .NET has DataAnnotations | Keep the .NET status codes and empty bodies; see [R7](#r7-controller). |
| `ModelState.IsValid` on an MVC form (`[FromForm]`) | `@Valid @ModelAttribute("model") X inputModel, BindingResult bindingResult`, plus a `ModelState` helper for the re-rendered form | See [WB3](#wb3-forms-names-ids-values-and-messages-like-the-tag-helpers). |
| `ConvertEmptyStringToNull` (MVC default) | A `String` editor in a `@ControllerAdvice` (`FormBindingAdvice`) | Spring binds `""` as `""` by default. |
| DataAnnotations (`[Required]`, `[RegularExpression]`, ...) | Bean Validation (`@NotNull`, `@NotBlank`, `@Pattern`, ...) via `spring-boot-starter-validation` | Error messages: copy the .NET texts. |
| Swashbuckle (`AddSwaggerGen`, `UseSwaggerUI`) | springdoc-openapi (`springdoc-openapi-starter-webmvc-ui`) | UI at `/swagger` (`springdoc.swagger-ui.path`), document at `/swagger/v1/swagger.json`; title via an `OpenAPI` bean, UI label via `springdoc.swagger-ui.urls[0].name`. See [R9](#r9-configuration-files). |
| `app.UseDefaultFiles(); app.UseStaticFiles();` | `src/main/resources/static/` | `index.html` is served at `/` automatically. |
| Health checks (`AddHealthChecks().AddSqlServer(...)`, `UseHealthChecks("/hc")`) | Spring Boot Actuator, health endpoint mapped to `/hc` | DataSource health indicators come for free. |
| `app.UseDeveloperExceptionPage()` | (nothing) | Boot's default error handling; do not expose stack traces. |
| `app.UseExceptionHandler("/Home/Error")` (MVC front-end) | An own `ErrorController` on `/error` that always renders the HTML error view | Boot's `BasicErrorController` negotiates on `Accept`; see [WB6](#wb6-error-handling). |
| `asp-append-version="true"` | Resource chain with the content strategy (`spring.web.resources.chain.strategy.content`) | Hash in the file name instead of `?v=`; see [WB2](#wb2-razor--thymeleaf). |

### Data access

| .NET | Java port | Notes |
|---|---|---|
| EF Core `DbContext` + `DbSet<T>` | Spring Data JPA: `@Entity` classes + `JpaRepository<T, ID>` interfaces | Customer, Vehicle, WorkshopManagementEventHandler. |
| EF Core code-first migrations (`Migrations/*_v1.cs`) | Flyway SQL migrations (`db/migration/V1__initial.sql`) | Translate the migration's `CreateTable`/`CreateIndex`/FKs into SQL by hand; `ddl-auto=validate` checks the mapping against it. |
| `dbContext.Database.Migrate()` at startup | Flyway runs automatically at startup | Create the database first (on `master`, with retry) in a `FlywayMigrationStrategy`. |
| `DbUpdateException` (e.g. duplicate key) | `DataIntegrityViolationException` | Only raised inside the `try` if the SQL runs there: use `saveAndFlush`. |
| `dbSet.Add(entity)` (always an INSERT) | `repository.save(entity)` on an entity that implements `Persistable` | Without `Persistable`, `save` of an entity with an assigned id is a `merge` (a silent UPDATE). See [R3](#r3-jpa-entity). |
| One `SaveChangesAsync()` | One transaction (`TransactionOperations.executeWithoutResult`, or the repository call's own transaction) | See [W9](#w9-workers-with-a-database-jpa). |
| Dapper (`conn.QueryAsync<T>(sql, param)`, `ExecuteAsync`) | Spring `JdbcClient` (`jdbcClient.sql(sql).param("x", x).query(T.class).list()`, `.update()`) | WorkshopManagementAPI, Invoice, Notification. Named parameters `:x` instead of `@x`. |
| `new SqlConnection(cs)` + `BeginTransaction()` | `DataSource` + `JdbcClient`, transaction via `TransactionTemplate` or `@Transactional` | |
| `Microsoft.Data.SqlClient` | `com.microsoft.sqlserver:mssql-jdbc` | |
| `SqlException.Number == 4060` (database not found) | `SQLException.getErrorCode() == 4060`, found by searching the cause chain (and `getNextException()`) of the `RuntimeException`: the driver's exception arrives wrapped in Spring's `CannotGetJdbcConnectionException` or in a Hikari exception | Used by the refdata repository; see [E9](#e9-the-refdata-repository). |

### Messaging

| .NET | Java port | Notes |
|---|---|---|
| `IMessagePublisher.PublishMessageAsync(type, msg, routingKey)` | `MessagePublisher.publishMessage(type, msg, routingKey)` | Blocking call. |
| `IMessageHandler.Start(callback)` / `Stop()` | `MessageHandler.start(callback)` / `stop()` | |
| `IMessageHandlerCallback.HandleMessageAsync(type, body)` → `Task<bool>` | `MessageHandlerCallback.handleMessage(type, body)` → `boolean` | `true` = ack. |
| `services.UseRabbitMQMessagePublisher(config)` / `UseRabbitMQMessageHandler(config)` | A `@Bean` that creates `RabbitMqMessagePublisher` / `RabbitMqMessageHandler` from a `RabbitMqSettings` bound with `Binder.get(environment).bindOrCreate("pitstop.rabbitmq-publisher" / "pitstop.rabbitmq-handler", RabbitMqSettings.class)` | The constructors validate the settings, like the .NET `Configuration` class. Why `Binder` and not `@ConfigurationProperties`: see [W4](#w4-the-message-handler-or-publisher-bean). |
| `MessageSerializer.Deserialize(body)` → `JObject`, then `messageObject.ToObject<T>()` | `MessageSerializer` from the library, reading the body directly into the service's own record | Wire format: camelCase ([ADR-0012](adr/0012-idiomatic-java-wire-format.md), `contracts/message-catalog.md`). |
| Event classes with `public readonly` fields + constructor | Records, with a convenience constructor that fills `messageType` | Each service declares only the records (and fields) it needs. |
| Value tuples `(string Id, string Name, ...)` | Named records (`CustomerInfo`, `VehicleInfo`) | No more `Item1/2/3` on the wire. |

### Language constructs

| C# | Java | Notes |
|---|---|---|
| `class` with `{ get; set; }` properties (DTO/POCO) | `record` (immutable) or a class with getters/setters (JPA entities, form-bound view models) | |
| `readonly` field | `final` field | |
| `const` / `static readonly` | `static final` | |
| `Guid` | `java.util.UUID` | Customer ids are `String` (UUID without dashes), as in .NET. |
| `DateTime` (local) | `LocalDateTime` / `LocalDate` | No offsets; the .NET code uses local time throughout. `DateTime.Now` → `LocalDateTime.now(clock)` with an injectable `Clock` where tests need control. |
| `TimeSpan` | `Duration` | |
| `decimal` | `BigDecimal` | Round with `setScale(2, RoundingMode.HALF_EVEN)` to match .NET `Math.Round` (banker's rounding). |
| `string.Format` / interpolation `$"..."` | `String.format`, `"...".formatted(...)` or concatenation | |
| `DateTime.ToString("yyyyMMddhhmmss")` | `DateTimeFormatter.ofPattern("yyyyMMddhhmmss")` | The format letters are mostly the same, but check each one: `ffffff` → `SSSSSS`, `tt` → `a`. |
| LINQ (`Where`, `Select`, `GroupBy`, `FirstOrDefault`) | Streams (`filter`, `map`, `Collectors.groupingBy`, `findFirst().orElse(null)`) | |
| `IEnumerable<T>` / `List<T>` | `List<T>` | |
| Nullable `T?` / `null` checks | `null` checks; `Optional<T>` only as a return type where it helps | Keep the .NET null semantics (e.g. a REST client returns `null` on 404). |
| Extension methods (e.g. `source.MapToDTO()`, business rules as `this` extensions) | Static methods (`Mappers.mapToDto(source)`) or, for mapping, `createFrom(source)` on the target type | |
| `dynamic` dispatch (`When(dynamic @event)` → `Handle(SpecificEvent e)`) | `sealed interface` + exhaustive pattern-matching `switch` | The compiler checks that every event type is handled. |
| Exceptions | Unchecked exceptions (`extends RuntimeException`) | Domain exceptions (`BusinessRuleViolationException`, ...) are unchecked. |
| `using (...) { }` | try-with-resources | |
| `async`/`await`, `Task<T>` | Plain blocking code returning `T` | See [async/await](#asyncawait) below. |

### Cross-cutting libraries

| .NET | Java port | Notes |
|---|---|---|
| Serilog (`Log.Information("{X}", x)`) | SLF4J + Logback (`log.atInfo().addKeyValue("X", x).log(...)`) | [ADR-0013](adr/0013-otlp-logging-to-seq.md), [conventions: logging](conventions.md#8-logging). |
| `Serilog.Sinks.Seq` | OpenTelemetry Logback appender → OTLP → Seq | `OpenTelemetryAppender.install(openTelemetry)` is required. |
| Serilog `Application` property | OpenTelemetry `service.name` (from `spring.application.name`) | |
| Polly `WaitAndRetry` for startup (RabbitMQ connect, DB init) | `Retry.run(retries, delay, description, action)` from the messaging library | Same counts and delays as .NET; unlike .NET's RabbitMQ connect it really retries (quirk Q12). |
| Polly retry + fallback in the WebApp (`ResiliencyHelper`) | Spring Framework 7 core `RetryTemplate` (`org.springframework.core.retry`) + try/catch fallback | No Spring Retry, no Resilience4j. Set the delay to zero (the default is 1 s); see [WB5](#wb5-polly--retrytemplate--fallback-resiliencyhelper). |
| Refit (`[Get("/customers/{id}")]` on an interface, `RestService.For<T>`) | Spring HTTP Interface client (`@GetExchange("/customers/{id}")` on an interface, proxied over `RestClient`) | Base URL from config; map 404 to `null` only where the .NET client wrappers do; see [WB4](#wb4-http-interface-clients--refit). |
| `services.AddHttpClient<I, T>()` | A prototype-scoped `RestClient.Builder` bean | Boot 4 auto-configures a builder only with `spring-boot-restclient` (not used). |
| Refit `ApiException` / `HttpRequestException` | `RestClientResponseException` (`HttpClientErrorException.NotFound`, ...) / `ResourceAccessException` | |
| Newtonsoft.Json | Jackson 3 (`tools.jackson.*`) | [conventions: JSON](conventions.md#9-json-jackson-3). |
| `System.Net.Mail` (`SmtpClient`, `MailMessage`) | `spring-boot-starter-mail` (`JavaMailSenderImpl`, `SimpleMailMessage`, `MimeMessageHelper`) | Inline image: `helper.addInline("banner.jpg", resource)`. See [W11](#w11-sending-mail). |
| Razor views (`.cshtml`), tag helpers, `_Layout.cshtml` | Thymeleaf templates, `th:*` attributes, layout as fragments (`th:replace`) | No Layout Dialect; see [WB2](#wb2-razor--thymeleaf). |
| `data-val-*` attributes generated by the tag helpers (jQuery unobtrusive validation) | Written literally in the template, copied from the rendered .NET HTML | Thymeleaf does not generate them; see [WB3](#wb3-forms-names-ids-values-and-messages-like-the-tag-helpers). |
| MSTest (`[TestClass]`, `[TestMethod]`, `Assert.AreEqual`) | JUnit 5 (`@Test`) + AssertJ (`assertThat(x).isEqualTo(y)`) | See [Porting tests](#porting-tests). |
| Moq (`new Mock<T>()`, `Setup`, `Verify`) | Mockito (`mock(T.class)`, `when(...)`, `verify(...)`) | |
| Microsoft.Playwright | Playwright for Java (`com.microsoft.playwright:playwright`) | Synchronous API; see the [UI test recipe](#ui-test-recipe). |

### async/await

The .NET code is `async` all the way down (`Task<T>`, `await`). The Java port uses **plain blocking code**: `async Task<Customer> GetCustomerAsync(...)` becomes `Customer getCustomer(...)`, and `await x` disappears.

Why:

- **It is a simple demo.** The services handle one message or one request at a time, with low load. Asynchronous code would add complexity (`CompletableFuture` chains or reactive types) without any measurable benefit, and would distract from the architecture that Pitstop demonstrates.
- **The platform does the scaling.** Spring MVC handles each request on its own thread, and the RabbitMQ Java client delivers messages on its own consumer threads. If blocking threads ever became a concern, Java 21+ **virtual threads** make blocking code cheap (`spring.threads.virtual.enabled=true`) without changing a line of business code.
- **It removes a class of .NET bugs.** Several .NET quirks come from mixing sync and async code (e.g. Q12: an `async` lambda passed to a synchronous Polly policy). Blocking code cannot have that problem.

Watch out for .NET code that relies on *not* awaiting something (fire-and-forget, `async void`, `Task.Run` without await): port the observable behavior, and add a comment.

### Things that look the same but are not

- **Route matching**: case-insensitive in ASP.NET, case-sensitive in Spring (Q18).
- **Bean lifetime**: .NET transient registrations become Spring singletons (Q9). Make sure singletons are thread-safe (no per-request state in fields).
- **RabbitMQ channels** are not thread-safe in Java either; the library's publisher synchronizes `publish`.
- **The `MessageType` header type**: .NET reads it as `byte[]` and decodes it as UTF-8. The Java client delivers string header values as `LongString`, whatever the publisher (a Java service or the management HTTP API used by `scripts/publish-test-message.sh`). Read it with `String.valueOf(...)`, never with a `(String)` cast.
- **JSON property names**: camelCase in Java, PascalCase on the .NET wire ([ADR-0012](adr/0012-idiomatic-java-wire-format.md)). Do not copy JSON samples from the .NET code; use `contracts/samples/`.
- **Rounding**: .NET `Math.Round(decimal)` rounds half to even; `BigDecimal.setScale(2, RoundingMode.HALF_UP)` does not.
- **Date format strings**: `hh` is a 12-hour clock in both, but `ffffff` (C#) is `SSSSSS` (Java), and `tt` is `a`.
- **`DateTime.Date` / `TimeSpan.Days`**: `LocalDateTime.toLocalDate()` / `Duration.toDays()`; mind truncation vs. rounding.
- **Inbound JSON property names**: Newtonsoft binds them case-insensitively, Jackson case-sensitively; a PascalCase property in a request body is ignored in Java (Q30).
- **Structs vs. references**: a missing nested object, `Guid` or `DateTime` in a .NET body becomes a default value; in Java it is `null` (Q39).
- **EF Core `Add` vs. Spring Data `save`**: insert vs. merge for entities with an assigned id ([R3](#r3-jpa-entity)).
- **Regex**: .NET's `\d` matches any Unicode digit and `$` matches before a final `\n` only; use `UNICODE_CHARACTER_CLASS | UNIX_LINES` (Q36).
- **`DateTime.Now` in a container** is UTC in both stacks (no time zone set).
- **`TimeSpan.Days > 0`** means "at least 24 hours" (`Days` truncates): `Duration.between(a, b).compareTo(Duration.ofDays(1)) >= 0`, not `> 1 day`.
- **`decimal` arithmetic and formatting** (the InvoiceService amounts):
  - `(decimal)aDouble` keeps at most 15 significant digits and strips trailing zeros: `new BigDecimal(d).round(new MathContext(15, RoundingMode.HALF_EVEN)).stripTrailingZeros()` (and `setScale(0)` if the scale became negative). Without the 15-digit rounding, `0.05` (3 minutes) is `0.05000000000000000277...` in binary, and `× 18.50` rounds to 0.93 instead of .NET's 0.92.
  - The scale follows .NET: `18.50M` has scale 2 (`new BigDecimal("18.50")`), a product's scale is the sum of the scales, `Math.Round(x, 2)` → `setScale(2, RoundingMode.HALF_EVEN)`, and `decimal.ToString()` → `toPlainString()` (`37.00`, not `37`).
  - `double.ToString()` (e.g. `TimeSpan.TotalHours`) is the shortest round-trip text without `.0`: `new BigDecimal(Double.toString(d)).stripTrailingZeros().toPlainString()` → `2`, `3.25`, `0.3333333333333333`. (.NET switches to exponent notation below 1E-05 and from 1E+15; not reproduced.) `TimeSpan.TotalHours` = ticks (100 ns) / 36,000,000,000.0.
- **String interpolation of `null`**: C# inserts an empty string, Java concatenation and `formatted` print `null`. Use `Objects.toString(x, "")` for every nullable value inserted into text.
- **Form/query binding of value types**: ASP.NET distinguishes "not posted" (struct default, valid) from "posted empty" (binding error); Spring binds both as "not set" unless the field has an initial value ([WB3](#wb3-forms-names-ids-values-and-messages-like-the-tag-helpers)).
- **`ConvertEmptyStringToNull`**: ASP.NET binds `""` and whitespace as `null`; Spring binds `""` as `""` unless an editor says otherwise.
- **Parameter names are case-insensitive in ASP.NET** (`?planningdate=`, form field `customer.name`) and case-sensitive in Spring (`@RequestParam("planningDate")`); the same family as Q18.
- **Error pages**: ASP.NET's exception handler always renders HTML; Spring Boot's `BasicErrorController` negotiates on `Accept` ([WB6](#wb6-error-handling)).
- **HTML encoding**: Razor encodes `+` and `'`, Thymeleaf does not; Thymeleaf writes boolean attributes (`selected`) and appended classes at the end of the tag. Compare DOMs, not bytes.


### Porting tests

- One Java test class per .NET test class, in a package that mirrors the .NET test folder (`DomainTests` → `domaintests`). Same test names with a lowercase first letter (`Create_Should_Create_A_New_Instance` → `create_Should_Create_A_New_Instance`); keep the arrange/act/assert comments.
- MSTest → JUnit 5 + AssertJ:
  - `Assert.AreEqual(expected, actual)` → `assertThat(actual).isEqualTo(expected)` (note the swapped order);
  - `Assert.Throws<T>(() => ...)` → `assertThrows(T.class, () -> ...)`, then `assertThat(ex.getMessage())`;
  - `CollectionAssert.AllItemsAreInstancesOfType(events, typeof(T))` → `assertThat(events).hasOnlyElementsOfType(T.class)`.
- Moq → Mockito: `new Mock<T>()` → `mock(T.class)`, `Setup(...).Returns(...)` → `when(...).thenReturn(...)`, `Verify(...)` → `verify(...)`, `It.IsAny<T>()` → `any()`.
- `DateTime.Today` → `LocalDate.now()` (a date) or `LocalDate.now().atStartOfDay()` (a date-time); `DateTime.Now` → `LocalDateTime.now()`, or the injected `Clock` when the code under test reads the clock.
- Test-data builders: .NET public get-only properties → `getX()`, `WithX` → `withX`; `InvalidOperationException` → `IllegalStateException`.
- `TestDataPrimitives` is copied to `<root>.testutils`; its tuple `(DateTime Start, DateTime End)` and `CarType` become nested records, so the copy stays one file. Its `GenerateRandomCharacters` uses `Next(length - 1)` (so `Z` is never generated); copy that as is, with a comment.
- Java-only tests (behavior the port could get wrong) go into separate classes, so the ported classes stay one-to-one with .NET.
- **Byte-exact output (golden files).** When the output must match .NET byte for byte (the invoice HTML, MIME structure, amounts), don't rely on reading the C# code: run the **real** .NET code and record its output. Phase 8 did this with a small .NET console harness that loads the service's compiled assemblies (copied out of the .NET Docker image), runs the real `InvoiceWorker` with a fake repository and a fake mail sender at a fixed time, and writes the results to files. Those files are copied into the Java test resources (`src/test/resources/dotnet-reference/`), and a Java test with the same fixed `Clock` compares its output byte for byte. The harness itself stays outside this repository (it needs the .NET binaries; it is kept in the original Pitstop repository under `tools/dotnet-reference-harness/`); only its output is committed. See [conventions: golden files](conventions.md#14-golden-files-for-byte-exact-output). For HTTP behavior, a throwaway ASP.NET Core app with the same controller and routing setup (`dotnet run app.cs`, see [R13](#r13-verify)) answers "what does .NET really return?" in the same way.

## Worker recipe

A worker is a .NET Generic Host app with an `IHostedService` that listens to a RabbitMQ queue (AuditlogService, NotificationService, InvoiceService, WorkshopManagementEventHandler) or runs a loop (TimeService). In Java it is a **non-web Spring Boot application** with a `SmartLifecycle` bean.

Reference implementations:

| Kind of worker | Reference | Extra sections |
|---|---|---|
| Message handler, no database | [`auditlog-service/`](../auditlog-service/) | W1–W8 |
| Message handler with JPA (EF Core in .NET) | [`workshop-management-event-handler/`](../workshop-management-event-handler/) | + [W9](#w9-workers-with-a-database-jpa) |
| Message handler with `JdbcClient` (Dapper in .NET) and plain-text mail | [`notification-service/`](../notification-service/) | + [W10](#w10-workers-with-jdbcclient-repositories), [W11](#w11-sending-mail) |
| Message handler with `JdbcClient` and HTML mail with an inline image | [`invoice-service/`](../invoice-service/) | + [W10](#w10-workers-with-jdbcclient-repositories), [W11](#w11-sending-mail) |
| Publisher only, runs on a timer (no queue) | [`time-service/`](../time-service/) | W1–W3, W6–W8 + [W12](#w12-publisher-only-workers-scheduling) |

Copy the reference's files and change only names, package and the handling logic.

### W1. Project files

| File | Take from the reference | Change |
|---|---|---|
| `pom.xml` | as-is | `artifactId` (= folder name), `name`, `description`; add your own dependencies (JPA, JDBC, mail, ...) |
| `Dockerfile` | as-is | nothing (workers have no `EXPOSE`/`HEALTHCHECK`); add a `RUN mkdir` only for directories you mount a volume on |
| `.dockerignore` | as-is | |
| `src/main/resources/logback-spring.xml` | **verbatim** | nothing |
| `src/main/resources/application*.yml` | as in W2 | names, queue, own settings |
| `OpenTelemetryAppenderInstaller.java` | **verbatim** | package |
| `MessagingConfiguration.java` (+ its test) | as-is | package; publisher variant in W4 |

**Dependencies** (versions from the Spring Boot BOM, except the pinned properties):

```xml
<properties>
    <java.version>25</java.version>
    <!-- Not in the Boot BOM. Pick the instrumentation release whose opentelemetry-bom matches the
         OpenTelemetry SDK version Boot manages (Boot 4.2.0 → SDK 1.68.0 → instrumentation 2.34.0). -->
    <opentelemetry-instrumentation.version>2.34.0-alpha</opentelemetry-instrumentation.version>
    <pitstop-infrastructure-messaging.version>1.0.0</pitstop-infrastructure-messaging.version>
</properties>

<dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter</artifactId></dependency>
<dependency><groupId>nl.pitstop</groupId><artifactId>pitstop-infrastructure-messaging</artifactId>
    <version>${pitstop-infrastructure-messaging.version}</version></dependency>
<dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-opentelemetry</artifactId></dependency>
<dependency><groupId>io.opentelemetry</groupId><artifactId>opentelemetry-exporter-otlp</artifactId></dependency>
<dependency><groupId>io.opentelemetry.instrumentation</groupId><artifactId>opentelemetry-logback-appender-1.0</artifactId>
    <version>${opentelemetry-instrumentation.version}</version></dependency>
<dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-test</artifactId>
    <scope>test</scope></dependency>
```

Plus `spring-boot-maven-plugin` in `<build><plugins>` (executable jar) and the Mockito agent setup from [conventions: testing](conventions.md#13-testing). No web starter: without one, Boot starts no web server.

Why not `spring-boot-starter-opentelemetry`: it also brings Micrometer metrics and tracing with OTLP exporters, which would push metrics and spans to an OpenTelemetry collector that Pitstop does not have. The `spring-boot-opentelemetry` module has only the SDK and the log export.

### W2. Configuration layout

```yaml
# application.yml (all profiles)
spring:
  application:
    name: AuditlogService        # the Serilog "Application" value of the .NET service = service.name in Seq
  profiles:
    default: dev
  main:
    keep-alive: true             # workers only: keep the JVM alive without a web server
pitstop:
  rabbitmq-handler:              # ≈ .NET section "RabbitMQHandler"; host per profile
    username: rabbitmquser
    password: DEBmbwkSrzy9D1T9cJfa
    exchange: Pitstop
    queue: Auditlog
    routing-key: ""
management:
  opentelemetry:
    logging:
      export:
        otlp:
          transport: http
```

| | `application-dev.yml` | `application-prod.yml` |
|---|---|---|
| `pitstop.rabbitmq-handler.host` | `localhost` | `rabbitmq` |
| `management.opentelemetry.logging.export.otlp.endpoint` | `http://localhost:5341/ingest/otlp/v1/logs` | `http://logserver/ingest/otlp/v1/logs` (Seq listens on 80 inside the network) |

Write the profile files in nested YAML form, as in the reference. The OTLP log exporter is only created when the endpoint is set. `management.otlp.logging.*` is the deprecated Boot 3 name: do not use it.

### W3. Logging (applies to every service, not only workers)

- `logback-spring.xml` keeps Boot's console output and adds the `OpenTelemetryAppender` with `<keyValuePairAttributesIncluded>*</keyValuePairAttributesIncluded>` (the successor of the deprecated `captureKeyValuePairAttributes`). The `io.opentelemetry` logger writes to the console only, so export failures (Seq down) are not fed back into the exporter.
- `OpenTelemetryAppenderInstaller` (`@Component`, `InitializingBean`) calls `OpenTelemetryAppender.install(openTelemetry)`. **Without it nothing reaches Seq.** Events logged before the install are buffered (max 1000) and sent afterwards.
- Structured properties: `log.atInfo().addKeyValue("MessageType", messageType).addKeyValue("Body", body).log("{} - {}", messageType, body);`
- Check in Seq (UI <http://localhost:5341> or the API):
  ```bash
  curl -s -G 'http://localhost:5341/api/events' -H 'Accept: application/json' \
    --data-urlencode 'count=5' --data-urlencode 'render=true' \
    --data-urlencode "filter=@Resource.service.name = 'AuditlogService'"
  ```
  The `service.name` resource attribute is `@Resource.service.name` in a Seq filter; the key/value pairs are ordinary properties (`MessageType = 'DayHasPassed'`).

### W4. The message handler (or publisher) bean

`RabbitMqSettings` is a record from the Spring-free messaging library, so it cannot carry `@ConfigurationProperties`, and `@ConfigurationProperties` on a `@Bean` method binds through setters, which a record does not have. Bind it with the `Binder` instead (constructor binding, same relaxed rules; environment overrides such as `PITSTOP_RABBITMQHANDLER_HOST` work):

```java
@Configuration(proxyBeanMethods = false)
class MessagingConfiguration {

    @Bean
    RabbitMqSettings rabbitMqHandlerSettings(Environment environment) {
        // bindOrCreate: a missing section gives defaults only, so validate(true) names every missing setting
        return Binder.get(environment).bindOrCreate("pitstop.rabbitmq-handler", RabbitMqSettings.class);
    }

    @Bean
    MessageHandler messageHandler(RabbitMqSettings rabbitMqHandlerSettings) {
        return new RabbitMqMessageHandler(rabbitMqHandlerSettings);   // validates the settings
    }
}
```

A publisher (TimeService, the APIs) uses the same shape with `pitstop.rabbitmq-publisher` and `@Bean(destroyMethod = "close") MessagePublisher messagePublisher(...)` returning `new RabbitMqMessagePublisher(settings)` (see [R8](#r8-publisher-bean)). Copy `MessagingConfigurationTest`, which proves the binding with a `Binder` over a `MapConfigurationPropertySource`.

### W5. The worker

| .NET | Java |
|---|---|
| `class XWorker : IHostedService, IMessageHandlerCallback` | `@Component class XWorker implements SmartLifecycle, MessageHandlerCallback` |
| `services.AddHostedService<XWorker>()` | `@Component` (Spring starts every `SmartLifecycle` bean after all singletons are created) |
| `StartAsync` → `_messageHandler.Start(this)` | `start()` → `messageHandler.start(this); running = true;` |
| `StopAsync` → `_messageHandler.Stop()` | `stop()` → `messageHandler.stop(); running = false;` |
| (none) | `isRunning()` → a `volatile boolean` |
| `Task<bool> HandleMessageAsync(string messageType, string message)` | `boolean handleMessage(String messageType, String body) throws Exception` |
| `DateTime.Now` | `LocalDateTime.now(clock)`, with a `@Bean Clock clock() { return Clock.systemDefaultZone(); }` in the application class; tests pass `Clock.fixed(...)` |
| `services.AddTransient<XConfig>(...)` reading a config section | `@ConfigurationProperties("pitstop.x") record XConfig(...)` + `@ConfigurationPropertiesScan` on the application class |
| `MessageSerializer.Deserialize(message)` → `JObject`, then `ToObject<T>()` | `MessageSerializer.deserialize(body)` → tree, then `MessageSerializer.jsonMapper().treeToValue(node, T.class)` (parse first, so invalid JSON fails at the same point as in .NET) |

```java
@Component
public class XWorker implements SmartLifecycle, MessageHandlerCallback {

    private static final Logger log = LoggerFactory.getLogger(XWorker.class);

    private final MessageHandler messageHandler;
    private volatile boolean running;

    public XWorker(MessageHandler messageHandler /* , repositories, Clock, config records */) {
        this.messageHandler = messageHandler;
    }

    /** Connect to RabbitMQ (blocks while the library retries, 9 x 5 s) and start receiving messages. */
    @Override
    public void start() {
        messageHandler.start(this);
        running = true;
    }

    @Override
    public void stop() {
        messageHandler.stop();
        running = false;
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public boolean handleMessage(String messageType, String body) throws Exception {
        // switch on messageType; deserialize body into your own record with MessageSerializer
        return true;   // true = ack. Return true for message types you ignore too.
    }
}
```

Behavior worth knowing:

- `start()` **blocks** while the library connects (up to 10 attempts, 5 s apart; quirk Q12 is fixed in Java). The service therefore survives starting before RabbitMQ. When all attempts fail, `start()` throws and the application exits with an error (in .NET the error was silently lost).
- `stop()` runs on SIGTERM / Ctrl+C (`docker stop`), before the beans are destroyed; the OpenTelemetry SDK is closed after it, which flushes the pending log records.
- Messages arrive on a RabbitMQ client thread, one at a time per channel. Do not keep per-message state in fields.
- An exception from `handleMessage` is logged by the library and leaves the message unacked (quirk Q13). The .NET workers that catch everything and ack anyway (Q14) must do the same in Java: copy the .NET `try`/`catch` boundaries exactly (the EventHandler parses the body *outside* its `try`, the Notification and Invoice workers inside).

### W6. Dockerfile

```dockerfile
# Build stage: JDK 25 + Maven, with the messaging library in the local Maven repository.
FROM pitstop-java-sdk-base:1.0 AS build
WORKDIR /build/app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B package -DskipTests

# Runtime stage: JRE 25 + curl, non-root user "pitstop", WORKDIR /app, JAVA_TOOL_OPTIONS.
FROM pitstop-java-runtime-base:1.0
COPY --from=build /build/app/target/*.jar app.jar
ENTRYPOINT ["java", "-jar", "app.jar"]
```

The build context is the service folder (`.dockerignore`: `target/`, IDE files). The runtime image runs as the non-root user `pitstop` (uid 10001): a directory you mount a volume on must exist in the image and belong to that user (the AuditlogService does `RUN mkdir -p /var/log/pitstop/auditlog`, as `pitstop`), otherwise Docker creates the mount point as root and the service cannot write.

### W7. Tests

Plain unit tests, no Spring context: construct the worker with a Mockito `MessageHandler` mock, a fixed `Clock` and `@TempDir` (or mocked repositories). Test `handleMessage` per message type, and that `start`/`stop` delegate to the handler. Port the .NET tests one-to-one first (see [Porting tests](#porting-tests)).

### W8. Verify

```bash
cd auditlog-service && mvn test && docker build -t pitstop-java/auditlogservice:1.0 .
docker run -d --name auditlogservice --network pitstop-java_default -e SPRING_PROFILES_ACTIVE=prod \
  -v "$PWD/../.containerdata/auditlog:/var/log/pitstop/auditlog" pitstop-java/auditlogservice:1.0
cd .. && scripts/publish-test-message.sh DayHasPassed     # then: the file, docker logs, Seq
```

The service's queue should show 0 unacked messages afterwards (RabbitMQ UI, <http://localhost:15672>).

### W9. Workers with a database (JPA)

For workers whose .NET version uses EF Core (WorkshopManagementEventHandler). Reference: [`workshop-management-event-handler/`](../workshop-management-event-handler/). Most of this also applies to the JPA-based APIs ([REST API recipe](#rest-api-recipe)).

- **Dependencies:** `spring-boot-starter-data-jpa`, `spring-boot-starter-flyway`, `org.flywaydb:flyway-sqlserver`, `com.microsoft.sqlserver:mssql-jdbc` (scope `runtime`). All versions come from the Boot 4.2 BOM (Hibernate 7.4, Flyway 12.11, mssql-jdbc 13.6). Maven prints two harmless `Could not transfer metadata ... 401` warnings: the `flyway-sqlserver` pom declares repositories that need credentials; the artifacts come from Maven Central anyway.
- **Boot 4 package names:** `org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy`, `org.springframework.boot.jdbc.autoconfigure.DataSourceProperties`.
- **Create the database before Flyway** (EF Core's `Migrate()` creates a missing database, Flyway does not): a `@Component` that implements `FlywayMigrationStrategy` (`dataaccess/DbInitializer.java`). It derives the `master` URL from `spring.datasource.url` (replaces `databaseName=...`), runs `IF DB_ID(N'<db>') IS NULL CREATE DATABASE [<db>]` over a plain `DriverManager` connection, then `flyway.migrate()`, both inside one `Retry.run(...)` with **that service's .NET retry policy** (EventHandler: `WaitAndRetry(5, 5 s)`; Customer/Vehicle: `10 × 10 s`). Boot runs the strategy before the `EntityManagerFactory`, so `ddl-auto=validate` sees the migrated schema. Details in [R5](#r5-creating-the-database--migratedb).
- **Mapping and schema:** see [R3](#r3-jpa-entity) and [R4](#r4-flyway-migration-from-the-ef-migration) (explicit PascalCase names, `PhysicalNamingStrategyStandardImpl`, `use_nationalized_character_data`, a Flyway `V1__initial.sql` translated from the EF migration). `UUID` ↔ `uniqueidentifier` and `LocalDateTime` ↔ `datetime2` work out of the box with Hibernate's `SQLServerDialect` (byte order verified: the GUID in SQL Server equals the `jobId` of the message).
- **EF `Add` = INSERT, Spring Data `save` = merge.** Entities whose ids come from the events (assigned ids) extend a small `@MappedSuperclass` that implements `Persistable<ID>` (`model/AssignedIdEntity.java`), so `save` inserts and a duplicate fails as in .NET. See [conventions: database access](conventions.md#6-database-access).
- **One transaction per message:** inject `TransactionOperations` (Boot's auto-configured `TransactionTemplate`) and wrap each handler's database work in `transactionOperations.executeWithoutResult(...)`. That is the counterpart of one EF Core `SaveChangesAsync`, and gives each message its own persistence context, so a failed message never affects the next one (the .NET problem Q22 cannot occur). Unit tests pass a fake `TransactionOperations` that runs the callback directly; no Spring context needed.
- **Make the error surface inside the `try`:** end each handler's transaction with `saveAndFlush(...)`. The flush executes the SQL in the repository call, whose exception translation turns SQL Server error 2627 into a `DataIntegrityViolationException` that the `catch` sees. Without the flush, the INSERT would only run at commit, outside the `catch`.
- **New related entities:** EF Core inserts new entities reachable from an added entity (object graph). JPA does not without cascades: save them explicitly (`customerRepository.save(customer)`) before the `saveAndFlush` of the owning entity. Hibernate orders the INSERTs correctly at the flush.
- **Logging of SQL errors:** a duplicate key also produces `WARN org.hibernate.orm.jdbc.error` lines (`HHH000247: ErrorCode: 2627 ...`) before the service's own warning. EF Core logs a comparable error. Left as is.
- **Flyway history table:** `dbo.flyway_schema_history` (EF Core: `__EFMigrationsHistory`). Nothing in the Java stack depends on the EF table.

### W10. Workers with JdbcClient repositories

For services whose .NET version uses Dapper and creates its database in code (NotificationService, InvoiceService; the WorkshopManagementAPI event store follows the same pattern). Reference: `notification-service/.../repositories/SqlServerNotificationRepository.java` and `NotificationServiceConfiguration.java`.

- **Dependencies:** `spring-boot-starter-jdbc` and `com.microsoft.sqlserver:mssql-jdbc` (scope `runtime`).
- **DataSource:** the auto-configured (Hikari) DataSource from `spring.datasource.url/username/password`, wrapped with `JdbcClient.create(dataSource)`. Hikari connects lazily, so the pool does not fail at startup when the database does not exist yet.
- **Database creation:** as in .NET, the repository constructor creates the database and the tables, inside `Retry.run(10, Duration.ofSeconds(10), "connecting to DB", ...)` (logs "Error connecting to DB. Retrying in 10 sec."). Connect to `master` first with a throw-away `DriverManagerDataSource` whose URL is derived with the same trick as .NET: `url.replace("<DbName>", "master")`. Then run the `IF OBJECT_ID('X') IS NULL CREATE TABLE ...` batch through the pooled `JdbcClient`. Copy the .NET DDL verbatim.
- **Bean:** register the repository with a `@Bean` method that receives the `DataSource` plus `@Value("${spring.datasource.url}")`, `username` and `password` (to derive the master connection). It is a singleton (Q9, fixed by the platform): the DB initialization runs once at startup, and if it finally fails, the bean creation fails and the app exits.
- **Queries:** keep the .NET SQL text; replace `@Name` with `:Name`. Bind every parameter explicitly with `.param("Name", value)`. (Dapper binds the object's properties by name, case-insensitively; `JdbcClient.paramSource(record)` is case-sensitive, so `:JobId` would not find `jobId()`.)
- **Mapping rows:** `.query(MyRecord.class)` maps columns to record components by name. SQL Server's column lookup is case-insensitive, so `CustomerId` → `customerId` works without aliases; `datetime2` → `LocalDateTime` works out of the box. Rows that the service never changes are records.
- **Dapper idioms:**
  - `QueryFirstOrDefault<T>` → `.query(T.class).list().stream().findFirst().orElse(null)` (not `.optional()`, which throws on more than one row).
  - `ExecuteAsync(sql, listOfParams)` (Dapper runs the statement once per element, without a transaction) → a `for` loop of `.update()` calls.
  - `date.Date` / `date.AddDays(1).Date` → `date.toLocalDate().atStartOfDay()` / `date.plusDays(1).toLocalDate().atStartOfDay()`.
- **Types:** `bit` → `boolean`, nullable `datetime2` → `LocalDateTime` (`null` for NULL): `select *` into a record works without aliases or a row mapper. Bind a `BigDecimal` for a `decimal(p,s)` column as is; a value that does not fit fails with SQL Server error 8115, as with Dapper (Q26). A `String` for a `text` column works too (mssql-jdbc sends `nvarchar`, as Dapper does).
- **A record per table row** also works for rows the service updates, as long as the updates happen in SQL (the InvoiceService's `MaintenanceJob`: finished/invoiced are SQL `update`s, never object changes).
- **`string.Split('|')`** → `split("\\|", -1)`: `String.split` takes a regex (escape the pipe) and drops trailing empty parts unless the limit is negative.
- **"Today" in a container** is the UTC date in both stacks (no time zone is set). Between 00:00 and 01:00 CET the host date and the container date differ; that matters only for manual tests with `publish-test-message.sh`.

### W11. Sending mail

References: `notification-service/.../notificationchannels/SmtpEmailNotifier.java` (plain text) and `invoice-service/.../communicationchannels/SmtpEmailCommunicator.java` (HTML with an inline image).

- Dependency: `spring-boot-starter-mail` (Jakarta Mail + Spring's `JavaMailSenderImpl`).
- Build the `JavaMailSenderImpl` in the notifier's constructor from the service's own `pitstop.email.{host,port,user,pwd}` settings (≈ the .NET `Email` section, bound to a record with `@ConfigurationProperties("pitstop.email")`). Do **not** set `spring.mail.host`: then Boot's mail auto-configuration stays off, and the notifier is in full control of its client. Quirk Q1 (.NET ignores the configured credentials and uses the literals `_username`/`_password`) is fixed in Java: set the configured user name and password, and `mail.smtp.auth=true`, only when a user name is configured.
- `mail.smtp.auth=true` is safe against MailDev: like .NET's `SmtpClient`, Jakarta Mail only authenticates when the server advertises `AUTH`, and MailDev 1.1.0 does not, so the mail goes out unauthenticated. `mail.smtp.starttls.enable=false` matches `SmtpClient.EnableSsl=false`.
- **Plain text** (NotificationService): `SimpleMailMessage` (`setFrom/setTo/setSubject/setText`), so `text/plain` (charset `us-ascii` for ASCII bodies, as .NET).
- **HTML + inline image** (InvoiceService): build the message with the **plain Jakarta Mail API** (`MimeMessage`, `MimeMultipart("mixed")`, `MimeBodyPart`), not with Spring's `MimeMessageHelper`, to get System.Net.Mail's structure (verified against the .NET output):
  ```
  multipart/mixed
    text/html; charset=us-ascii (utf-8 if the body is not pure ASCII)
    application/octet-stream; name=banner.jpg   base64, Content-Disposition: inline, Content-ID: <banner.jpg>
  ```
  `MimeMessageHelper(mime, true)` nests the image in a `multipart/related`, labels it `image/jpeg` and chooses the transfer encoding itself. Note that .NET's `new Attachment(fileName)` does **not** derive the media type from the extension (`application/octet-stream; name=...`, no file name in the disposition; quirk Q55).
- **Base64 for the HTML part, because of bare line feeds.** `AppendLine` on Linux gives `\n`. .NET sends an ASCII body as quoted-printable and encodes each `\n` as `=0A`, so the receiver decodes exactly `\n`. Jakarta Mail's quoted-printable (and 7bit) encoder turns a bare `\n` into a CRLF line break, so the decoded body would contain `\r\n`. With **base64** the decoded HTML is byte-for-byte the .NET HTML (verified in MailDev). Set `Content-Transfer-Encoding: base64` *after* `setText`, which resets the content headers. (The wire encoding differs from .NET; a hand-written .NET-style quoted-printable encoder would close that gap for no difference a mail reader can see.)
- **Charset rule** (as .NET's `MailMessage.Body`): pure ASCII → `us-ascii`, otherwise `utf-8` (`StandardCharsets.US_ASCII.newEncoder().canEncode(body)`).
- **Compose in the worker, convert in the sender.** A small `MailMessage` record (from, to, subject, body, bodyHtml, attachments) replaces `System.Net.Mail.MailMessage`, because the worker cannot create a `MimeMessage` without the sender's session; the communicator converts it. Read the attachment's content when the `Attachment` record is created (as .NET's constructor opens the file), so a missing file fails in the worker, not inside the swallowing `try` of Q21. The banner is a classpath resource (`assets/banner.jpg`).
- **Q21 (faithful):** only the actual send is inside the swallowing `try`: `try { mailSender.send(mime); } catch (RuntimeException ex) { /* swallowed: quirk Q21 */ }`, then log "... sent ..." anyway. No retry and no error log, because .NET's synchronous Polly policy never sees the async failure and its `ContinueWith` logs "sent" regardless.
- `StringBuilder.AppendLine(x)` → `append(x).append(System.lineSeparator())`, with the literal `\n`s inside the .NET strings kept as they are. The body is byte-identical on Linux (the Docker containers of both stacks).
- **Amounts in the text:** see "`decimal` arithmetic and formatting" under [Things that look the same but are not](#things-that-look-the-same-but-are-not).

### W12. Publisher-only workers (scheduling)

For a worker that does not consume a queue but publishes on a timer (TimeService). Reference: [`time-service/`](../time-service/) (`TimeWorker.java`).

- **Messaging bean:** the publisher variant of W4 (= [R8](#r8-publisher-bean)): `rabbitMqPublisherSettings` bound with `Binder.bindOrCreate("pitstop.rabbitmq-publisher", ...)` and `@Bean(destroyMethod = "close") MessagePublisher`. Copy `MessagingConfigurationTest` from the CustomerManagementAPI (including the env-var override test). Spring stops `SmartLifecycle` beans before it destroys the other beans, so the last iteration never publishes on a closed connection.
- **The loop:** the .NET `while (true) { ...; Thread.Sleep(n); }` (started with `Task.Run` in `StartAsync`) becomes a single-thread `ScheduledExecutorService` that the worker creates in `start()` and shuts down in `stop()`:
  ```java
  scheduler = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().name("time-worker").daemon(true).factory());
  scheduler.scheduleWithFixedDelay(this::checkDayHasPassed, 0, checkInterval.toNanos(), TimeUnit.NANOSECONDS);
  ```
  - `scheduleWithFixedDelay` (not `AtFixedRate`): the delay counts from the end of each iteration, exactly like a `Thread.Sleep` after the work. Initial delay 0: the .NET loop checks immediately.
  - One thread: iterations never overlap, so the worker's state (`lastCheck`) needs no locking.
  - `stop()`: `shutdown()` cancels the periodic task, then `awaitTermination` (5 s) lets a running iteration finish, with `shutdownNow()` as fallback. `start()`/`stop()` are `synchronized` and guarded by `running`, so a restart creates a fresh executor and a double `start()` does not create a second one.
  - Daemon thread + `spring.main.keep-alive: true`: the JVM stays up because of keep-alive, and a context that fails to stop cleanly can never hang the process on the scheduler thread.
  - Not `@Scheduled`/`@EnableScheduling`: it cannot be stopped per bean via `SmartLifecycle`, and it adds Spring's scheduling infrastructure for what the JDK already offers.
- **Catch exceptions inside the scheduled task.** A `ScheduledExecutorService` **silently** cancels a periodic task when one run throws: the process keeps running but never runs the task again. Catch `RuntimeException` in the iteration and log it (the messaging library throws `UncheckedIOException` or the client's `AlreadyClosedException`, both unchecked). This is also why the TimeService does not reproduce .NET's crash on a failed publish (quirk Q42).
- **Testability:** make the loop body a package-private method (`checkDayHasPassed()`) and drive it from the tests with a hand-advanced `Clock` (`MutableClock` in the test tree: a `Clock` subclass with a `volatile Instant` and `advance(Duration)`). Test the lifecycle separately with the real scheduler and a tiny interval (10 ms), using Mockito's `timeout(...)` / `after(...).never()`.
- **Timing settings:** hard-coded .NET timings become a `@ConfigurationProperties` record with `Duration` components (`pitstop.time.check-interval`, `pitstop.time.day-length`). The faithful values live in `application.yml` (also in the dev profile, so the Notification and Invoice services are not flooded while you develop; shorten per run with `--pitstop.time.day-length=1m`), and the compact constructor rejects missing/zero/negative values with the property name. Spring parses `10s`, `1d` and ISO `PT10S`. Env vars: `PITSTOP_TIME_CHECKINTERVAL`, `PITSTOP_TIME_DAYLENGTH`. A test loads `application.yml` with `YamlPropertySourceLoader` and asserts that the defaults are the .NET values.
- **`TimeSpan.Days > 0`** means "at least 24 h": `Duration.between(lastCheck, now).compareTo(dayLength) >= 0`.

## REST API recipe

The recipe for an HTTP API that stores its own data with JPA and publishes an event after each change. Reference service: **CustomerManagementAPI** ([`customer-management-api/`](../customer-management-api/)). The VehicleManagementAPI ([`vehicle-management-api/`](../vehicle-management-api/), Phase 4) follows it and adds a hand-written validation with a 400 text; Phase 6 (WorkshopManagementAPI) reuses the web, health, Swagger and publisher parts, but stores its data with `JdbcClient` (see [W10](#w10-workers-with-jdbcclient-repositories)) instead of JPA.

### R1. Project skeleton

```
customer-management-api/
  pom.xml  Dockerfile  .dockerignore
  src/main/java/nl/pitstop/customermanagementapi/
    CustomerManagementApiApplication.java      @SpringBootApplication (≈ Program.cs)
    OpenTelemetryAppenderInstaller.java        verbatim from the worker recipe
    commands/RegisterCustomer.java             record, implements Command
    events/CustomerRegistered.java             record, implements Event, createFrom(command)
    model/Customer.java                        @Entity, createFrom(command)
    dataaccess/CustomerRepository.java         JpaRepository (≈ DbSet)
    dataaccess/DatabaseInitializer.java        FlywayMigrationStrategy (≈ MigrateDB)
    controllers/CustomersController.java       @RestController
    configuration/MessagingConfiguration.java  publisher bean
    configuration/OpenApiConfiguration.java    OpenAPI title/version
  src/main/resources/
    application.yml  application-dev.yml  application-prod.yml  logback-spring.xml
    db/migration/V1__initial.sql
    static/index.html                          copied from wwwroot/
  src/test/java/...                            controller slice test + mapping tests
```

The .NET `Mappers/Mappers.cs` has no counterpart: each mapping is a static `createFrom(source)` on its target type (`Customer.createFrom(command)`, `CustomerRegistered.createFrom(command)`).

**pom.xml** (parent `spring-boot-starter-parent` 4.2.0, `java.version` 25):

| Dependency | Replaces |
|---|---|
| `spring-boot-starter-webmvc` | ASP.NET Core MVC |
| `spring-boot-starter-actuator` | `AddHealthChecks()` |
| `spring-boot-starter-data-jpa` | EF Core |
| `spring-boot-starter-flyway` + `org.flywaydb:flyway-sqlserver` | EF migrations |
| `com.microsoft.sqlserver:mssql-jdbc` (scope `runtime`) | `Microsoft.Data.SqlClient` |
| `org.springdoc:springdoc-openapi-starter-webmvc-ui` (version pinned in a property, it is not in the Boot BOM: `3.2.1` for Boot 4.2.0; 3.2.0 targets Boot 4.1.x) | Swashbuckle |
| `nl.pitstop:pitstop-infrastructure-messaging:1.0.0` | `Pitstop.Infrastructure.Messaging` |
| `spring-boot-starter-validation`: only when the .NET command has DataAnnotations. **None of the three APIs has any** (the VehicleManagementAPI's license-number check is code in the action, see R7), so none of them uses it | DataAnnotations |
| the OpenTelemetry logging dependencies from [W1](#w1-project-files) | Serilog |
| test: `spring-boot-starter-test` + `spring-boot-starter-webmvc-test` (Boot 4 moved `@WebMvcTest` into its own module) | MSTest + Moq |

### R2. Commands and events

Records with `messageId` and `messageType` first and a convenience constructor that fills `messageType` (see [conventions](conventions.md#10-code-style)). The command is the HTTP body, so its field names are the catalog's camelCase names (`contracts/samples/commands/*.json`). The event factory gives the event a **new** `messageId` and copies the fields from the **command** (as the .NET mapper does, not from the stored entity):

```java
public static CustomerRegistered createFrom(RegisterCustomer command) {
    return new CustomerRegistered(UUID.randomUUID(), command.customerId(), command.name(), ...);
}
```

### R3. JPA entity

- A class (not a record) with a `protected` no-arg constructor, a full constructor, getters/setters and `static createFrom(command)`.
- Explicit PascalCase names: `@Table(name = "Customer")`, `@Column(name = "CustomerId", length = 450)` for the key, `@Column(name = "Name")` etc. With `spring.jpa.hibernate.naming.physical-strategy: org.hibernate.boot.model.naming.PhysicalNamingStrategyStandardImpl`, Hibernate uses these names verbatim (Boot's default strategy would turn them into `customer_id`).
- `spring.jpa.properties.hibernate.use_nationalized_character_data: true` maps `String` to `nvarchar`, like EF Core; without it `ddl-auto=validate` fails on `nvarchar` vs `varchar`.
- **Client-assigned keys need `Persistable`.** When the key is set by the client (customer id, license number), Spring Data's `save()` sees a non-null id, assumes the entity exists and calls `merge()`: a duplicate key silently **updates** the existing row. EF Core's `Add()` always inserts, so a duplicate fails (→ 500). Implement `Persistable<ID>` with a `@Transient boolean isNew = true` that `@PostLoad`/`@PostPersist` reset (see `model/Customer.java`), and mark `getId()`/`isNew()` with `@JsonIgnore` when the entity is returned as JSON.
- The .NET controllers return the entity itself, so the Java controllers do too: its getters define the JSON (camelCase, declaration order, `null`s written as `null`, matching the .NET responses). A separate DTO is only needed where .NET has one.

### R4. Flyway migration from the EF migration

Translate `Migrations/*_v1.cs` by hand into `src/main/resources/db/migration/V1__initial.sql`: same table and column names, the exact types from the `type:` arguments (`nvarchar(450)`, `nvarchar(max)`, ...), `NULL`/`NOT NULL` from `nullable:`, and the constraint names (`PK_Customer`, `FK_...`, `IX_...`). Example:

```sql
CREATE TABLE [Customer] (
    [CustomerId] nvarchar(450) NOT NULL,
    [Name] nvarchar(max) NULL,
    ...
    CONSTRAINT [PK_Customer] PRIMARY KEY ([CustomerId])
);
```

`spring.jpa.hibernate.ddl-auto: validate` makes startup fail when the entity and the migration disagree (missing table/column, incompatible type), so a mistake shows up immediately. Flyway records what it applied in `dbo.flyway_schema_history`.

### R5. Creating the database (≈ MigrateDB)

EF Core's `Database.Migrate()` creates a missing database; Flyway does not. A `@Component` that `implements FlywayMigrationStrategy` (package `org.springframework.boot.flyway.autoconfigure` in Boot 4) replaces the default "just migrate":

```java
@Override
public void migrate(Flyway flyway) {
    String databaseName = databaseName(url);
    Retry.run(10, Duration.ofSeconds(10), "initializing database " + databaseName, () -> {
        createDatabaseIfNotExists(databaseName);   // plain JDBC connection to master
        flyway.migrate();
    });
}
```

- The connection to `master` is a one-off `DriverManager.getConnection(...)` with the datasource URL in which `databaseName=<db>` is replaced by `databaseName=master` (the pool itself points at the database that may not exist yet). Check with `SELECT DB_ID(?)`, then `CREATE DATABASE [<db>]`.
- `Retry.run(10, 10s)` is the .NET `WaitAndRetry(10, 10s)` around `Migrate()`: 1 attempt + 10 retries, also covering SQL Server that is still starting. Use the retry policy of the service you port (the EventHandler uses 5 × 5 s).
- Spring Boot runs the strategy before the JPA `EntityManagerFactory` is built, so `ddl-auto=validate` sees the migrated schema.
- Copy `DatabaseInitializer` as-is; only the class's Javadoc mentions the service.

### R6. Repository

`interface CustomerRepository extends JpaRepository<Customer, String>` replaces the `DbSet`. `findAll()` ≈ `ToListAsync()`.

**GET by key: a derived `findBy<Key>` query, not `findById`.** The .NET lookup is `FirstOrDefaultAsync(c => c.CustomerId == customerId)`; its literal counterpart is a derived query:

```java
Optional<Customer> findByCustomerId(String customerId);    // WHERE CustomerId = ?
```

Why not `findById`: SQL Server's default collation compares case-insensitively, so `GET /api/customers/3F8A...` finds the stored `3f8a...` in both stacks. But `findById` (`EntityManager.find`) fills the key of the returned entity with the **requested** value, so the response echoes `"customerId":"3F8A..."`, while EF Core returns the key as stored. A derived query reads the key from the row. This applies to every client-assigned string key that is returned to the client (`findByLicenseNumber` in the VehicleManagementAPI); see [conventions: database access](conventions.md#6-database-access). `findById` is fine for internal lookups whose key is not echoed.

### R7. Controller

```java
@RestController
@RequestMapping("/api/customers")            // lowercase: quirk Q18
@Tag(name = "Customers")                    // Swashbuckle's group name (controller name)
public class CustomersController {
    @GetMapping                              // → ResponseEntity.ok(repository.findAll())
    @GetMapping("/{customerId}")             // → findByCustomerId(...).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build())
    @PostMapping                             // → register(@RequestBody RegisterCustomer command), see below
}
```

The POST action, step by step (mirrors the .NET `RegisterAsync`):

1. `Customer customer = Customer.createFrom(command);`
2. `repository.saveAndFlush(customer);` — **`saveAndFlush`**, so the INSERT (and a key violation) happens inside the `try`, like `SaveChangesAsync()`.
3. Publish the event: `messagePublisher.publishMessage(event.messageType(), event, "")` — after the save, without an outbox (the dual write of Q15).
4. Return 201 with an absolute `Location`, like `CreatedAtRoute`:
   ```java
   URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
           .path("/{customerId}").buildAndExpand(customer.getCustomerId()).toUri();
   return ResponseEntity.created(location).body(customer);
   ```
   (`fromCurrentRequestUri()`, not `fromCurrentRequest()`, so a query string is not copied into the header.)
5. `catch (DataAccessException ex)` → `ResponseEntity.status(500).build()`: the counterpart of `catch (DbUpdateException)`, with the same empty body. Hibernate already logs the SQL error.

**Status codes and bodies.** Keep the .NET ones exactly; Spring Boot's defaults differ:

| Case | .NET | Spring default | What to do |
|---|---|---|---|
| `NotFound()` | 404, empty body | — | `ResponseEntity.notFound().build()` (empty) |
| `ModelState.IsValid == false` → `BadRequest()` | 400, empty body | 400 with a JSON error body (`HttpMessageNotReadableException`) | `@ExceptionHandler(HttpMessageNotReadableException.class)` in the controller → `ResponseEntity.badRequest().build()` |
| `StatusCode(500)` | 500, empty body | — | `ResponseEntity.status(INTERNAL_SERVER_ERROR).build()` |
| Unhandled exception | 500 (developer exception page in Development; empty in Production) | 500 with Boot's JSON error body | Leave the default (stack traces are not exposed) |
| `BadRequest("text")` | 400, `text/plain; charset=utf-8`, the bare text (without an `Accept` header, or `*/*`) | — | Return `ResponseEntity<?>` (the body is the entity or the text, like `IActionResult`) and `ResponseEntity.badRequest().body(text)`: Spring writes a `String` as `text/plain;charset=UTF-8`. Only `Accept: application/json` differs (quirk Q44) |
| Route value that cannot be bound (`Guid`, `DateTime` with `ModelState` check) | 400, empty body | 400 with a JSON error body (`MethodArgumentTypeMismatchException`) | `@ExceptionHandler(MethodArgumentTypeMismatchException.class)` → `ResponseEntity.badRequest().build()`, or bind as `String` and parse yourself (see [E11](#e11-controllers-mirroring-the-net-model-binding)) |
| No `Content-Type` on a POST/PUT | 415 | 415 | nothing |

**ModelState vs. Bean Validation.** ModelState is invalid when the body cannot be read (missing, `null`, malformed JSON, a non-UUID `messageId`) **or** a DataAnnotation fails. The first group is `HttpMessageNotReadableException` in Spring (handled above). Only when the .NET command has DataAnnotations (`[Required]`, `[RegularExpression]`, ...) add `spring-boot-starter-validation`, the Bean Validation annotations on the record components, and `@Valid @RequestBody` + a `BindingResult` parameter (or a `MethodArgumentNotValidException` handler) that produces the same status and text as .NET. The CustomerManagementAPI's `RegisterCustomer` has no attributes, so it has no Bean Validation.

**Hand-written validation (VehicleManagementAPI).** The .NET `RegisterVehicle` has no DataAnnotations: the license number is checked in the action, after `ModelState.IsValid` (`if (!Regex.IsMatch(...)) return BadRequest($"...")`). Port it as the same code in the controller, not as Bean Validation: that keeps the .NET order (unreadable body → empty 400 first, then the regex → 400 with the text) and the exact text ("... was not in the correct format.", while the WorkshopManagementAPI's `LicenseNumber` says "is not"). Compile the regex with the same flags as `LicenseNumber` (`CASE_INSENSITIVE | UNICODE_CHARACTER_CLASS | UNIX_LINES`, quirk Q36). Verified edge cases (against .NET itself):

| Case | .NET | Java port |
|---|---|---|
| Invalid license number | 400, `text/plain`, the bare text | the same |
| Missing `licenseNumber` (e.g. `{}`) | 500, empty body (`Regex.IsMatch(null)` → `ArgumentNullException`, not caught) | 500 with Boot's JSON error body (NPE from `Pattern.matcher(null)`) |
| `licenseNumber` as a JSON number (`123`) | coerced to `"123"` → 400 with the text | the same (Jackson coerces too) |
| `"messageId": null` | 400, empty | 201 (quirk Q39) |
| Missing `messageId` | 201 (`Guid.Empty`) | 201 (`null`; never used) |
| Final `\n` in the license number | 201, `Location: .../AB-12-CD%0A` | the same |

Accepted platform differences: routes are matched case-sensitively and the `Location` header carries the lowercase path (Q18); JSON property names in the body are matched case-sensitively too (Q30).

### R8. Publisher bean

```java
@Configuration(proxyBeanMethods = false)
class MessagingConfiguration {
    @Bean
    RabbitMqSettings rabbitMqPublisherSettings(Environment environment) {
        return Binder.get(environment).bindOrCreate("pitstop.rabbitmq-publisher", RabbitMqSettings.class);
    }

    @Bean(destroyMethod = "close")
    MessagePublisher messagePublisher(RabbitMqSettings rabbitMqPublisherSettings) {
        return new RabbitMqMessagePublisher(rabbitMqPublisherSettings);   // validates, connects with retry
    }
}
```

- `Binder` binds the record through its constructor (see [W4](#w4-the-message-handler-or-publisher-bean)); `PITSTOP_RABBITMQPUBLISHER_HOST` works.
- A singleton: one connection, opened at startup with `Retry.run(9, 5s)`, closed on shutdown. This fixes Q9 (.NET opens a connection per HTTP request). If RabbitMQ stays unreachable for ~45 seconds the service fails to start instead of failing silently (Q12).

### R9. Configuration files

`application.yml` (shared):

```yaml
spring:
  application:
    name: CustomerManagementAPI           # the Serilog "Application" value = service.name in Seq
  profiles:
    default: dev
  datasource:
    username: sa
    password: 8jkGh47hnDw89H@q8LN2        # demo secret, as in .NET (B2)
  jpa:
    open-in-view: false
    hibernate:
      ddl-auto: validate
      naming:
        physical-strategy: org.hibernate.boot.model.naming.PhysicalNamingStrategyStandardImpl
    properties:
      hibernate:
        use_nationalized_character_data: true
server:
  port: 5100
management:
  endpoints:
    web:
      base-path: /
      exposure:
        include: health
      path-mapping:
        health: hc
springdoc:
  api-docs:
    path: /swagger/v1/swagger.json        # same URL as Swashbuckle
  swagger-ui:
    path: /swagger                        # redirects to /swagger-ui/index.html
    urls:
      - name: VehicleManagement API - v1  # = SwaggerEndpoint(url, name) in .NET (.NET says "CustomerManagement API - v1": Q10, fixed in Java)
        url: /swagger/v1/swagger.json
pitstop:
  rabbitmq-publisher:
    username: rabbitmquser
    password: DEBmbwkSrzy9D1T9cJfa
    exchange: Pitstop
```

plus the `management.opentelemetry.*` logging properties from [W2](#w2-configuration-layout) (merged into the existing `management:` block). The profile files only hold the hosts:

| | `application-dev.yml` | `application-prod.yml` |
|---|---|---|
| `spring.datasource.url` | `jdbc:sqlserver://localhost:1434;databaseName=CustomerManagement;encrypt=true;trustServerCertificate=true` | `jdbc:sqlserver://sqlserver:1433;databaseName=CustomerManagement;...` |
| `pitstop.rabbitmq-publisher.host` | `localhost` | `rabbitmq` |
| `management.opentelemetry.logging.export.otlp.endpoint` | `http://localhost:5341/ingest/otlp/v1/logs` | `http://logserver/ingest/otlp/v1/logs` |

### R10. Swagger, health and the static page

- **Swagger**: an `OpenAPI` bean with the .NET title and version (`new OpenAPI().info(new Info().title("CustomerManagement API").version("v1"))`), plus the `springdoc.*` properties above. springdoc logs a WARN at startup that the docs are enabled; that is expected (Swashbuckle is enabled in every environment in .NET too). `/swagger` redirects to `/swagger-ui/index.html`, and the document is OpenAPI 3.1.
- **Health**: `/hc` returns `{"status":"UP",...}` (HTTP 200) or 503 when the database is down. The DataSource health indicator comes for free (≈ `AddDbContextCheck`). .NET returns the plain text `Healthy`; only the status code matters to the Docker health check.
- **index.html**: copy `wwwroot/index.html` to `src/main/resources/static/index.html`; Boot serves it at `/` (≈ `UseDefaultFiles` + `UseStaticFiles`).

### R11. Logging and Dockerfile

Apply the logging setup ([W3](#w3-logging-applies-to-every-service-not-only-workers)) and the Dockerfile ([W6](#w6-dockerfile)) of the worker recipe unchanged (`OpenTelemetryAppenderInstaller` in the root package). For an API the Dockerfile adds `EXPOSE <port>` and the `HEALTHCHECK` (see [conventions: Dockerfile pattern](conventions.md#12-dockerfile-pattern)). The compose entry depends on `rabbitmq` and `sqlserver` with `condition: service_healthy` and repeats the health check with a `start_period`.

### R12. Tests

No .NET tests exist for the APIs; add focused ones (no database, no RabbitMQ):

- **Controller slice test**: `@WebMvcTest(CustomersController.class)` (package `org.springframework.boot.webmvc.test.autoconfigure`), `MockMvc`, and `@MockitoBean` for the repository and the `MessagePublisher`. Cover: GET all; GET by id 200 (incl. that `id`/`new` from `Persistable` are not in the JSON) and 404 with an empty body; POST 201 + absolute `Location` + publish with the right type and routing key `""`; POST with a `DataIntegrityViolationException` → 500, empty body, nothing published; POST with an empty, `null`, malformed or non-UUID body → 400, empty body, nothing saved or published.
- **Mapping tests** for every `createFrom` (incl. the new `messageId` of the event) and a serializer test that the event's JSON property names and order match the catalog.
- Small unit tests for the helpers (`DatabaseInitializer.databaseName/masterUrl`, the `Binder` binding incl. an env-var override).
- **Parity tests for regexes and parsers** (`LicenseNumberPatternTest`): a `@ParameterizedTest` whose expected values were produced by .NET itself. Build non-ASCII inputs from code points (`Character.toString(0x0661)`), so the test source stays ASCII and nothing gets lost in tools and editors. Pin known differences (Q43) in a separate test, so they are documented instead of untested.

### R13. Verify

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 25)
cd customer-management-api && mvn test && mvn spring-boot:run      # dev profile, infra from scripts/start-infra.sh

# temporary queue bound to the Pitstop exchange, to see the published event
curl -u rabbitmquser:DEBmbwkSrzy9D1T9cJfa -X PUT -H 'content-type: application/json' \
  -d '{"durable":false}' http://localhost:15672/api/queues/%2F/tmp-check
curl -u rabbitmquser:DEBmbwkSrzy9D1T9cJfa -X POST -H 'content-type: application/json' \
  -d '{"routing_key":""}' http://localhost:15672/api/bindings/%2F/e/Pitstop/q/tmp-check

curl -i -X POST http://localhost:5100/api/customers -H 'content-type: application/json' \
  --data @../contracts/samples/commands/RegisterCustomer.json            # 201 + Location
curl -i http://localhost:5100/api/customers/3f8a1c2e9b7d4e6fa0c5d3b2e1f4a6c7   # 200
curl -i http://localhost:5100/api/customers/unknown                          # 404
curl -i -X POST http://localhost:5100/api/customers -H 'content-type: application/json' \
  --data @../contracts/samples/commands/RegisterCustomer.json            # 500 (duplicate id)
../scripts/peek-queue.sh tmp-check                                       # CustomerRegistered, camelCase
curl http://localhost:5100/hc                                            # {"status":"UP",...}
open http://localhost:5100/swagger

curl -u rabbitmquser:DEBmbwkSrzy9D1T9cJfa -X DELETE http://localhost:15672/api/queues/%2F/tmp-check
```

Then build the image (`docker build -t pitstop-java/<service>:1.0 .`), run it on the compose network with the prod profile, check `docker inspect --format '{{.State.Health.Status}}'` → `healthy`, and look for `service.name = <ServiceName>` in Seq (http://localhost:5341).

Tips:

- zsh does not word-split variables: `R='-u user:pw'; curl $R ...` sends one broken argument and gets a 401 from the RabbitMQ management API. Write the `-u` literally or use an array (`A=(-u user:pw); curl "${A[@]}"`).
- The Swagger UI configuration (incl. the UI label) is at `/swagger/v1/swagger.json/swagger-config`; `/swagger-ui/swagger-config` is a 404 with our `api-docs.path`.
- **.NET ground truth without the .NET stack:** a throwaway file-based ASP.NET Core app with the original controller logic, run with `dotnet run app.cs`. Use `#:sdk Microsoft.NET.Sdk.Web`, `#:package Microsoft.AspNetCore.Mvc.NewtonsoftJson@10.0.0` and **`#:property PublishAot=false`**: without that property, file-based apps turn on the AOT feature switches, and every MVC request fails with `NotSupportedException: IsConvertibleType is not initialized...`. Run it with `ASPNETCORE_ENVIRONMENT=Production` to see the Production error bodies.

## Event-sourcing recipe

> Part 1 (E1–E5, the domain) was written in Phase 6a; part 2 (E6–E12, persistence, command handlers, controllers) in Phase 6b/6c. Reference: [`workshop-management-api/`](../workshop-management-api/).

### E1. Domain model

The reference service is the WorkshopManagementAPI (`nl.pitstop.workshopmanagementapi`, [`workshop-management-api/`](../workshop-management-api/)). The packages mirror the .NET folders: `domain.core`, `domain.entities`, `domain.valueobjects`, `domain.businessrules`, `domain.exceptions`, `commands`, `events`.

```mermaid
classDiagram
  class Entity {
    getId()
  }
  class AggregateRoot {
    getVersion()
    getOriginalVersion()
    getEvents()
    clearEvents()
    #replayEvents(history)
    #raiseEvent(event)
    #when(event)*
  }
  class WorkshopPlanning {
    create(date)$
    planMaintenanceJob(command)
    finishMaintenanceJob(command)
    getJobs()
  }
  class WorkshopPlanningEvent {
    <<sealed interface>>
  }
  Entity <|-- AggregateRoot
  AggregateRoot <|-- WorkshopPlanning
  WorkshopPlanningEvent <|.. WorkshopPlanningCreated
  WorkshopPlanningEvent <|.. MaintenanceJobPlanned
  WorkshopPlanningEvent <|.. MaintenanceJobFinished
  WorkshopPlanning o-- MaintenanceJob
  MaintenanceJob o-- Vehicle
  MaintenanceJob o-- Customer
```

(`Entity<I>`, `AggregateRoot<I, E extends Event>`; the type parameters are left out of the diagram.)

| .NET | Java port | Why |
|---|---|---|
| `AggregateRoot<TId>` with `List<Event>` | `AggregateRoot<I, E extends Event>` | The second type parameter is the aggregate's **sealed** event interface, so `when(E)` can be an exhaustive `switch`. |
| `protected abstract void When(dynamic @event)` + private `Handle(SpecificEvent e)` overloads | `protected abstract void when(E event)`, implemented as `switch (event) { case WorkshopPlanningCreated e -> handle(e); ... }` | The compiler checks that every event type is handled (no `default`): adding a type to `permits` without a `case` is a compile error. `dynamic` would fail at run time. |
| Base constructor `AggregateRoot(id, events)` replays the history | `protected final void replayEvents(history)`, called by the subclass constructor right after `super(id)` | A Java base-class constructor that calls the overridable `when` runs it **before** the subclass's field initializers, which would then silently overwrite the replayed state (Effective Java, item 19). |
| `Version`, `OriginalVersion` | `getVersion()`, `getOriginalVersion()` | Same semantics: replaying increments both; `raiseEvent` increments only `version`. `originalVersion` is the expected version for optimistic concurrency. |
| `GetEvents()` returns the internal list | `getEvents()` returns a read-only **view** of it | Callers can't add events behind the aggregate's back; the view still reflects later events, like .NET. |
| `IsReplaying` | not ported | Set but never read in .NET (dead code, Q34). |
| `ValueObject` base class (`GetAtomicValues`, `==`/`!=` operators) | `ValueObject` marker interface + **records** | Records get component-wise `equals`/`hashCode` for free (same-type only, like the .NET `GetType()` check). Java has no operator overloading: compare with `equals`/`Objects.equals`, never `==`. |
| `Timeslot.Create(...)`, `LicenseNumber.Create(...)` factories with validation | Records that validate in the **compact constructor**; a `create(...)` factory is kept for readability and parity | An invalid value object cannot exist, whichever way it is created (also when Jackson creates it). |
| Implicit conversions (`LicenseNumber` → `string`, `WorkshopPlanningId` → `string`/`DateTime`) | Accessors: `value()`, `toLocalDate()` | Java has no implicit conversions. `toString()` is not overridden; use `value()` where the text is needed. |
| Business rules as extension methods (`command.PlannedMaintenanceJobShouldFallWithinOneBusinessDay()`) | Static methods in final classes, the extended object as first parameter, statically imported in the aggregate (`plannedMaintenanceJobShouldFallWithinOneBusinessDay(command)`) | Java has no extension methods. |
| Domain exceptions (`: Exception`) | Unchecked (`extends RuntimeException`), with the same 3 constructors | |
| `Mappers.MapToMaintenanceJobPlanned(this PlanMaintenanceJob)` | `MaintenanceJobPlanned.createFrom(PlanMaintenanceJob)` (new random `messageId`) | The `createFrom` convention. |
| Tuples `(string Id, string Name, string TelephoneNumber)` | Named records `CustomerInfo`, `VehicleInfo` (package `events`, shared by the event and the command) | ADR-0012: no `Item1/2/3` on the wire. |
| `DateTime planningDate` | `LocalDate` for the planning date (aggregate, id, command-handler parameter); `LocalDateTime` for times and for `WorkshopPlanningCreated.date` (= `date.atStartOfDay()`) | The id is a date; the wire format of the event stays a date-time at midnight (catalog). |
| `Regex.IsMatch(value, pattern, RegexOptions.IgnoreCase)` | `Pattern.compile(pattern, CASE_INSENSITIVE \| UNICODE_CHARACTER_CLASS \| UNIX_LINES)` | Reproduces .NET semantics: Unicode `\d`, and `$` only before a final `\n` (Q36). |

### E2. How the aggregate works

```java
public class WorkshopPlanning extends AggregateRoot<WorkshopPlanningId, WorkshopPlanningEvent> {
    private List<MaintenanceJob> jobs; // no initializer: set by applying WorkshopPlanningCreated

    public WorkshopPlanning(LocalDate date, List<? extends WorkshopPlanningEvent> events) {
        super(WorkshopPlanningId.create(date));
        replayEvents(events);
    }

    public void planMaintenanceJob(PlanMaintenanceJob command) {
        // 1. check business rules (throw BusinessRuleViolationException)
        plannedMaintenanceJobShouldFallWithinOneBusinessDay(command);
        // ...
        // 2. raise the event: applies it (when) + keeps it (getEvents) + version++
        raiseEvent(MaintenanceJobPlanned.createFrom(command));
    }

    @Override
    protected void when(WorkshopPlanningEvent event) {
        switch (event) {                       // exhaustive: no default
            case WorkshopPlanningCreated e -> handle(e);
            case MaintenanceJobPlanned e -> handle(e);
            case MaintenanceJobFinished e -> handle(e);
        }
    }
}
```

Rules of thumb:

1. **Command methods check, `handle` methods apply.** All checks (business rules, "job not found") happen before `raiseEvent`. The `handle` methods run during replay too, so they must not check anything that could fail or have side effects.
2. **The event is the state change.** Never change fields in a command method; only `handle` changes state.
3. **The sealed interface is the event-type registry.** `WorkshopPlanningEvent.class.getPermittedSubclasses()` is the complete, compiler-checked list of types the event store must be able to deserialize.
4. **Events and commands are records** with the convenience constructor that fills `messageType` (see the [message catalog](../contracts/message-catalog.md)). Don't add `getX()`/`isX()` methods to them: Jackson would serialize those as extra properties. (The same goes for domain records such as `Timeslot.isWithinOneDay()`: domain objects are mapped to DTOs before they are serialized.)
5. **Keep the messages and the quirks.** Exception messages are copied verbatim (tests compare them), including the Q35 message that says "more than 3". (The Q2 message that missed "not" has since been fixed in Java, see the [quirks backlog](quirks-backlog.md#q2-finishing-an-unknown-job-returns-500).)

### E3. Porting the domain tests

Follow [Porting tests](#porting-tests). Specific to the WorkshopManagementAPI: one Java test class per .NET test class (package `domaintests`, mirroring `DomainTests`), the 8 test-data builders in `testdatabuilders`, and Java-only tests in separate classes (`JavaPortDomainTests`, `MessageContractTests`), so the ported classes stay one-to-one with .NET.

### E4. Platform differences in the domain

- **Missing nested objects in a command body.** The .NET tuples, `Guid` and `DateTime` are structs: a missing JSON property becomes a default (`(null, null, null)`, `Guid.Empty`, `DateTime.MinValue`). In Java they are `null`, so e.g. a `PlanMaintenanceJob` without `customerInfo` is a `NullPointerException` (500) in Java, where .NET plans a job with an all-null customer. Not emulated (Q39).
- **Planning date as `LocalDate`.** In .NET a route value with a time part (`2026-11-26T10:00`) would leak the time into `WorkshopPlanningCreated.date`; the WebApp always sends `yyyy-MM-dd`, so there is no practical difference.

### E5. Seams for 6b and 6c

**Aggregate API (6b command handlers, 6c controllers):**

```java
// get-or-create (PlanMaintenanceJobCommandHandler)
WorkshopPlanningId aggregateId = WorkshopPlanningId.create(planningDate);      // LocalDate planningDate
WorkshopPlanning planning = repository.getById(aggregateId.value());           // null when unknown
if (planning == null) planning = WorkshopPlanning.create(planningDate);
planning.planMaintenanceJob(command);                                          // or finishMaintenanceJob

// persist + publish (no outbox: Q15)
List<WorkshopPlanningEvent> events = planning.getEvents();
repository.save(planning.getId().value(), planning.getOriginalVersion(), planning.getVersion(), events);
for (WorkshopPlanningEvent e : events) messagePublisher.publishMessage(e.messageType(), e, "");
```

- **Repository interface (6b):** `EventSourceRepository<T>` with `T getById(String id)` and `void save(String id, int originalVersion, int newVersion, List<? extends Event> newEvents)` (the .NET `IEventSourceRepository<T>`, blocking).
- **Restoring from the event store:** `new WorkshopPlanning(LocalDate.parse(aggregateId), events)` with `List<WorkshopPlanningEvent>` in `Version` order (`WorkshopPlanningId.toLocalDate()` does the same parse).
- **Event-type registry:** `MessageType` column → class. Build it explicitly (`Map.of("WorkshopPlanningCreated", WorkshopPlanningCreated.class, ...)`, as the plan says), or derive it from `WorkshopPlanningEvent.class.getPermittedSubclasses()` (keyed by `getSimpleName()`); either way it is complete by construction. `MessageContractTests.every_WorkshopPlanningEvent_Is_A_Published_Event_With_A_Sample` already asserts the 3 permitted types.
- **`EventData` JSON:** the event records round-trip through `MessageSerializer` (proven by `MessageContractTests` against the samples). Indented output: `MessageSerializer.jsonMapper().writerWithDefaultPrettyPrinter().writeValueAsString(e)`. The stored JSON is camelCase (the .NET store is PascalCase; no interop, [ADR-0012](adr/0012-idiomatic-java-wire-format.md)).
- **Database creation:** the event store creates its database and tables in code with `Retry.run(10, 10s)`, like the [W10](#w10-workers-with-jdbcclient-repositories) repositories.
- **Events are never cleared** by the .NET handlers (`clearEvents()` exists but is unused); a planning is loaded per request, so this does not matter.
- **Exceptions the controllers see (6c):** `BusinessRuleViolationException` (plan and finish → 409 `{errorMessage}`; finish was an unmapped 500 until Q2 was fixed in Java), `MaintenanceJobNotFoundException` (→ 404, empty body; also Q2), `InvalidValueException` (start ≥ end, or an invalid license number → unmapped 500, as in .NET), plus 6b's `ConcurrencyException` (→ 500).
- **DTO mapping (6c):** `WorkshopPlanningDto.createFrom(WorkshopPlanning)` etc. Getters: `MaintenanceJob.getPlannedTimeslot().startTime()/endTime()`, `getActualTimeslot()` (null until finished), `getVehicle().getId().value()`, `getCustomer().getId()`, `getStatus()`. Q4: don't copy `Vehicle.getOwnerId()` into `VehicleDto`. `WorkshopPlanningDto.date` = `planning.getId().toLocalDate().atStartOfDay()` to keep the .NET `DateTime` shape.
- **Controller route parameter (6c):** the planning date is bound as a `String` and parsed by the controller, to mirror .NET's model binding (see [E11](#e11-controllers-mirroring-the-net-model-binding)). The finish action binds `jobId` but uses the body's `jobId` (Q23). The plan action's `Location` header contains a type name (Q38).
- **Command-handler tests (6b):** the 8 builders exist in `nl.pitstop.workshopmanagementapi.testdatabuilders`; put the handler tests in `nl.pitstop.workshopmanagementapi.commandhandlertests` (mirrors `CommandHandlerTests`). They need Mockito, so add the Mockito agent setup ([conventions: testing](conventions.md#13-testing)). See [E10](#e10-command-handlers).
- **pom:** 6b adds `spring-boot-starter-jdbc` + `mssql-jdbc`; 6c adds `spring-boot-starter-webmvc`, `-actuator`, springdoc (no `-validation`: the .NET commands have no DataAnnotations, see [R1](#r1-project-skeleton)), the `@SpringBootApplication` class in `nl.pitstop.workshopmanagementapi`, the `spring-boot-maven-plugin`, the logging setup and the Dockerfile ([REST API recipe](#rest-api-recipe)).

The 4 .NET command-handler tests (ported in 6b):

| .NET class | Test |
|---|---|
| `PlanMaintenanceJobCommandHandlerTests` | `Given_An_Existing_Job_The_Handler_Should_Handle_The_Command` |
| `PlanMaintenanceJobCommandHandlerTests` | `Given_A_Non_Existing_Job_The_Handler_Should_Return_Null` (despite the name, it asserts a planning is returned: a new one, saved with versions 0 → 2) |
| `FinishMaintenanceJobCommandHandlerTests` | `FinishMaintenanceJob_Handler_Should_Handle_Command` |
| `FinishMaintenanceJobCommandHandlerTests` | `Given_A_Non_Existing_Job_The_Handler_Should_Return_Null` |

### E6. Project layout (6b/6c)

```
workshop-management-api/src/main/java/nl/pitstop/workshopmanagementapi/
  WorkshopManagementApiApplication.java      @SpringBootApplication + @Bean Clock (≈ Program.cs)
  OpenTelemetryAppenderInstaller.java        verbatim (W3)
  configuration/ConnectionStrings.java       @ConfigurationProperties("pitstop.connection-strings") record
  configuration/PersistenceConfiguration.java  two Hikari DataSources + the repositories
  configuration/MessagingConfiguration.java  publisher bean (R8, verbatim)
  configuration/OpenApiConfiguration.java    title "WorkshopManagement API"
  repositories/EventSourceRepository.java    ≈ IEventSourceRepository<T>
  repositories/SqlServerWorkshopPlanningEventSourceRepository.java
  repositories/SqlServerRefDataRepository.java  implements CustomerRepository + VehicleRepository
  repositories/{ConcurrencyException,DatabaseNotCreatedException}.java
  repositories/model/{Aggregate,AggregateEvent,Customer,Vehicle}.java   row records
  commandhandlers/{Plan,Finish}MaintenanceJobCommandHandler.java        @Component, no interface
  controllers/{WorkshopPlanning,RefData}Controller.java
  dtos/{WorkshopPlanning,MaintenanceJob,Vehicle,Customer}Dto.java, dtos/BusinessRuleViolation.java
```

The .NET `Mappers.MapToDTO` overloads are `createFrom(source)` factories on the DTO records. The command-handler interfaces (`IPlanMaintenanceJobCommandHandler`, ...) are not ported: there is one implementation each, and Mockito mocks a class just as well.

### E7. Two DataSources

.NET has two connection strings (`EventStoreCN`, `WorkshopManagementCN`). Spring Boot's DataSource auto-configuration creates only one, so both are built by hand in `PersistenceConfiguration`:

- **Settings:** the record `ConnectionStrings(Connection eventStore, Connection workshopManagement)` with `Connection(url, username, password)`, bound from `pitstop.connection-strings.event-store.*` / `.workshop-management.*` (a JDBC URL does not carry the credentials the way an ADO.NET connection string does). The URLs are per profile; the credentials are in `application.yml` (B2). Env-var overrides: see [conventions: database access](conventions.md#6-database-access).
- **Beans:** `HikariDataSource eventStoreDataSource(...)` and `workshopManagementDataSource(...)`, each with a pool name (`EventStore`, `WorkshopManagement`) so the Hikari log lines tell them apart. Inject them with `@Qualifier("eventStoreDataSource")` etc.
- **What backs off:** with two DataSource beans and none `@Primary`, Boot's single-DataSource auto-configurations (DataSource, `JdbcClient`, `DataSourceTransactionManager`) back off. That is fine: each repository creates its own `JdbcClient.create(dataSource)`.
- **Health:** Actuator's DB health indicator picks up both: `/hc` has a `db` component with `eventStoreDataSource` and `workshopManagementDataSource` (≈ `AddSqlServer(..., name: "EventStoreHC")` and `"WorkshopManagementStoreHC"`). A missing database makes `/hc` DOWN (503), as the .NET check is Unhealthy. So the API only becomes healthy once the EventHandler has created the `WorkshopManagement` read DB.
- Hikari connects lazily: the read-DB pool does not fail at startup when that database does not exist yet; a missing database fails on first use.

### E8. The event store

`SqlServerWorkshopPlanningEventSourceRepository` ports the .NET class one-to-one; keep its SQL (with `:Name` parameters bound by `.param("Name", value)`, see W10).

- **Database creation** in the constructor, like .NET: `log.info("Initialize Database")`, then `Retry.run(10, 10 s, "connecting to DB", ...)` (.NET `WaitAndRetryAsync(10, 10 s)`; this one really retries in .NET too). It connects to `master` with a throw-away `DriverManagerDataSource` whose URL is `url.replace("WorkshopManagementEventStore", "master")` (the .NET `Replace` trick), runs `IF NOT EXISTS(...) CREATE DATABASE WorkshopManagementEventStore;`, then the .NET DDL batch through the pool: `WorkshopPlanning([Id] varchar(50) PK, [CurrentVersion] int)` and `WorkshopPlanningEvent([Id] varchar(50) FK, [Version] int, [Timestamp] datetime2(7), [MessageType] varchar(75), [EventData] text, PK(Id, Version))`. A singleton (Q9 fixed by the platform): it runs once at startup, not per request; if it finally fails, the app does not start.
- **One connection per call, opened with retry.** .NET opens a `SqlConnection` per `GetByIdAsync`/`SaveAsync` with `WaitAndRetryAsync(5, 5 s)` around **only** `conn.OpenAsync()`. The Java port does the same: `Retry.run(5, 5 s, "connecting to DB", () -> dataSource.getConnection())`, then all work on that connection through `JdbcClient.create(new SingleConnectionDataSource(conn, true))` (`suppressClose`, so the client does not close it after each statement), and try-with-resources returns it to the pool. Do **not** wrap the whole read or save in `Retry.run`: the retry catches every exception and would retry a `ConcurrencyException`. That is also why the save does not use Spring's `TransactionTemplate`: the transaction must live on the connection that the retry opened.
- **Save (optimistic concurrency), exactly the .NET flow:**
  1. `conn.setAutoCommit(false)` (≈ `BeginTransaction()`).
  2. `select * from WorkshopPlanning where Id = :Id` → `.query(Aggregate.class).optional()` (≈ `QuerySingleOrDefault`).
  3. Existing aggregate: `update WorkshopPlanning set [CurrentVersion] = :NewVersion where [Id] = :Id and [CurrentVersion] = :CurrentVersion;` with `CurrentVersion = originalVersion`. New aggregate: `insert WorkshopPlanning ([Id], [CurrentVersion]) values (:Id, :CurrentVersion)` with `newVersion`.
  4. 0 rows affected → `throw new ConcurrencyException()`. A `finally` rolls back whenever the commit was not reached (.NET: an explicit `Rollback()` before the throw, and the `using` block's dispose for any other error), and resets auto-commit before the connection goes back to the pool.
  5. One `insert WorkshopPlanningEvent` per new event with `Version = originalVersion + 1, + 2, ...`, `Timestamp = LocalDateTime.now(clock)` (`DateTime.Now`; inject the `Clock`), `MessageType = e.messageType()` and the indented JSON.
  6. `conn.commit()`.

  Two concurrent saves of an existing planning: the second `update` waits for the first transaction's row lock, then finds the old version gone → 0 rows → `ConcurrencyException` → 500 (verified with 8 parallel POSTs: 4 × 201, 4 × 500, nothing published for the losers). Two concurrent saves of a **new** planning end in a primary-key violation instead (quirk Q49).
- **`EventData`:** `MessageSerializer.jsonMapper().writerWithDefaultPrettyPrinter().writeValueAsString(e)` (≈ `Formatting.Indented`); camelCase (ADR-0012), and Jackson's pretty printer writes `"key" : value`. The column is `text` (non-Unicode, as in .NET; quirk Q51).
- **Event-type registry:** `static final Map<String, Class<? extends WorkshopPlanningEvent>> EVENT_TYPES = Map.of("WorkshopPlanningCreated", WorkshopPlanningCreated.class, ...)` replaces .NET's `Type.GetType("Pitstop.WorkshopManagementAPI.Events." + messageType)`. A unit test checks it against `WorkshopPlanningEvent.class.getPermittedSubclasses()`, so a new event type cannot be forgotten. An unknown type throws `IllegalStateException("Unknown event type '<type>' in the event store.")` (.NET: an `ArgumentNullException` from `ToObject(null)`; both end in a 500).
- **Restore:** read the rows `order by [Version]`, deserialize each with `MessageSerializer.deserialize(eventData, EVENT_TYPES.get(messageType))`, and return `new WorkshopPlanning(LocalDate.parse(aggregateId), events)`; `null` when the `WorkshopPlanning` row does not exist.
- **Row records:** `Aggregate(id, currentVersion)` and `AggregateEvent(id, version, timestamp, messageType, eventData)`; `JdbcClient` maps the PascalCase columns to the record components by name (case-insensitively), `datetime2` → `LocalDateTime`, `text` → `String`.
- **Retry exhaustion:** the library's `Retry` throws an `IllegalStateException` that wraps the last error, where Polly rethrows the original; both end in a 500 (per request) or a failed startup.

### E9. The refdata repository

`SqlServerRefDataRepository(DataSource)` implements both `CustomerRepository` and `VehicleRepository` (one singleton; .NET registers two transient instances). `select * from Customer` / `Vehicle` (into a new `ArrayList`, as .NET's `AddRange`), and `QueryFirstOrDefault` → `.list().stream().findFirst().orElse(null)`.

`HandleSqlException` → `handleSqlException(RuntimeException)`: SQL Server error **4060** ("Cannot open database requested by the login") becomes `DatabaseNotCreatedException("WorkshopManagement database not found. This database is automatically created by the WorkshopManagementEventHandler. Run this service first.")`; anything else is rethrown unchanged. In Java, the driver's `SQLServerException` arrives wrapped (in Spring's `CannotGetJdbcConnectionException`, or in a Hikari pool exception that is not a `DataAccessException`), so catch `RuntimeException` and search the cause chain and each `SQLException.getNextException()` chain (≈ .NET's `ex.Errors`). The Java exception keeps the SQL error as its cause (.NET drops it). Verified: with the read-DB URL pointed at a nonexistent database, `GET /api/refdata/customers` → 500 with `DatabaseNotCreatedException` in the log, and `/hc` → DOWN.

### E10. Command handlers

`@Component` classes with constructor injection of `MessagePublisher` and `EventSourceRepository<WorkshopPlanning>` (Spring resolves the generic type). `handleCommand(LocalDate planningDate, Command command)` follows E5: get (or, for Plan, create) → execute → `save(id, originalVersion, version, events)` → publish each event with routing key `""`, after the save and without an outbox (Q15). Finish returns `null` when there is no planning. Domain and concurrency exceptions propagate to the controller.

Tests (`commandhandlertests`, the 4 ported .NET tests): Moq's `Setup` + `VerifyAll()` + `VerifyNoOtherCalls()` become `when(...).thenReturn(...)` where a value is returned, one `verify(...)` per .NET setup, and `verifyNoMoreInteractions(...)`. `It.Is<IEnumerable<Event>>(p => p.First()... && p.Last()...)` → `argThat((List<? extends Event> p) -> p.getFirst()... && p.getLast()...)`.

### E11. Controllers: mirroring the .NET model binding

Routes `/api/workshopplanning` and `/api/refdata` (lowercase, Q18). What the .NET actions do, verified against ASP.NET Core 10, and how the port reproduces it:

| Case | .NET | Java port |
|---|---|---|
| Route `planningDate` | `DateTime` model binding (invariant culture): `2026-11-26`, `2026-11-26T10:00` (time ignored by the id), but also `11-26-2026`, ... | Bound as `String`, parsed by `parsePlanningDate`: ISO date or ISO date-time (time dropped); anything else is "invalid" (Q45) |
| Invalid date on `GET {date}` | No `ModelState` check: `DateTime.MinValue` → looks up `0001-01-01` → 404 | The same: invalid → `LocalDate.of(1, 1, 1)` → 404 (Q46) |
| Invalid date on the other 3 actions | `ModelState` invalid → 400, empty | 400, empty |
| Route `jobId` not a GUID (GET job, PUT finish) | 400, empty (also for PUT, where the value is unused, Q23) | `@PathVariable UUID` + `@ExceptionHandler(MethodArgumentTypeMismatchException)` → 400, empty. Only the dashed GUID form is accepted (Q47) |
| Body empty, `null`, malformed, wrong type (`"jobId": "x"`) | 400, empty | `@ExceptionHandler(HttpMessageNotReadableException)` → 400, empty |
| Body `{}` | 201: a job with `Guid.Empty`, `DateTime.MinValue`, all-null customer/vehicle | 500 (`NullPointerException`): Q39, accepted |
| No `Content-Type` | 415 | 415 |
| Plan OK | 201 + `Location` (Q38, see below) + `WorkshopPlanningDTO` | The same |
| Plan, business rule | 409 `{"errorMessage": "..."}` | `ResponseEntity.status(CONFLICT).body(new BusinessRuleViolation(ex.getMessage()))` |
| Plan/finish, `ConcurrencyException` | `Log.Error("Unable to save changes. Try again, and if the problem persists see your system administrator.")` + empty 500 (the `ModelState` error is never sent) | The same |
| Finish OK / no planning | 200 empty / 404 | `ok().build()` / `notFound().build()` |
| Finish unknown or already finished job | Unhandled → 500 (Q2) | 404 (empty) / 409 `{errorMessage}`: Q2 fixed in Java |
| `GET` actions | `catch (Exception ex) { Log.Error(ex.ToString()); throw; }` | `catch (RuntimeException ex) { log.error(ex.toString(), ex); throw ex; }` |

**The `Location` of a planned job (Q38).** `CreatedAtRoute("GetByDate", new { planningDate = planning.Id }, ...)` passes the `WorkshopPlanningId` object as the route value, and ASP.NET Core formats it with `Convert.ToString`, i.e. its type name (verified: `.../api/WorkshopPlanning/Pitstop.WorkshopManagementAPI.Domain.ValueObjects.WorkshopPlanningId`). The port reproduces the mechanism with the Java type name:

```java
URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
        .path("/api/workshopplanning/{planningDate}")
        .buildAndExpand(planning.getId().getClass().getName())   // Faithful port: quirk Q38
        .toUri();
```

**DTOs** are records in the .NET property order; `MaintenanceJobDto.status` is computed in `createFrom` (`"Planned"` when both actual times are null, else `"Completed"`); `VehicleDto.ownerId` stays `null` (Q4). Jackson writes nulls and `LocalDateTime` as `2026-11-26T08:00:00`, like Newtonsoft. The refdata endpoints return the row records as is (`ownerId` filled).

**Tests:** `@WebMvcTest` slices with `@MockitoBean` for `EventSourceRepository<WorkshopPlanning>` (a generic mock bean works), the two handlers, and the refdata repositories. MockMvc has no servlet error page, so for the unhandled 500s (e.g. `InvalidValueException`) assert that the exception leaves the controller: `assertThatThrownBy(() -> mockMvc.perform(...)).hasRootCauseInstanceOf(...)`. The slice does not load `PersistenceConfiguration`, so no database is touched.

**Compose:** no `depends_on` on the EventHandler (as in .NET). `/hc` stays DOWN until the EventHandler has created the `WorkshopManagement` read DB; with a `start_period` of 30 s the API turns healthy at the first check after that.

### E12. Verify (6b/6c)

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 25)
cd workshop-management-api && mvn test && docker build -t pitstop-java/workshopmanagementapi:1.0 .
docker run -d --name workshopmanagementapi --network pitstop-java_default -e SPRING_PROFILES_ACTIVE=prod \
  -p 5200:5200 pitstop-java/workshopmanagementapi:1.0
# plan (201 + Location), 409s, finish (200), unknown job (500), GET planning / job, refdata, /hc, /swagger
sqlcmd ... -Q "select * from WorkshopManagementEventStore.dbo.WorkshopPlanningEvent order by Version"
grep MaintenanceJob .containerdata/auditlog/$(date -u +%F)-auditlog.txt
```

## WebApp recipe

> Written in Phase 9. Reference: [`web-app/`](../web-app/).

The recipe for a server-rendered MVC front-end that calls other services over HTTP. The WebApp has no database and no messaging; its job is to look and behave exactly like the .NET WebApp, because the UI test (Phase 10) drives it by element ids, form-field names and page titles (see [WB13](#wb13-the-ui-test-contract-element-ids)).

```mermaid
flowchart LR
  B[Browser<br/>jQuery unobtrusive validation] -->|GET, form POST| C[Controller<br/>Bean Validation + ModelState]
  C -->|invalid form| F[Same view again<br/>with the .NET messages]
  C -->|valid / GET| H[ResiliencyHelper<br/>1 + 5 attempts, no delay]
  H --> R[Rest*Api wrapper<br/>404 → null]
  R -->|HTTP Interface client<br/>on RestClient| A[Customer / Vehicle /<br/>WorkshopManagement API]
  H -->|success| V[Thymeleaf view<br/>in the layout fragment]
  H -->|all attempts failed| O[Offline view<br/>of the area]
```

### WB1. Project layout

```
web-app/
  pom.xml  Dockerfile  .dockerignore  .gitignore (static/dist)
  package.json  pnpm-lock.yaml  vite.config.js  Assets/{main.js,site.css,site.js}   front-end sources (as .NET)
  src/main/java/nl/pitstop/webapp/
    WebAppApplication.java                 @SpringBootApplication + Clock bean (≈ Program.cs)
    OpenTelemetryAppenderInstaller.java    verbatim (W3)
    configuration/ApiServiceLocations.java @ConfigurationProperties("pitstop.api-service-locations")
    configuration/RestClientConfiguration.java   prototype RestClient.Builder (≈ AddHttpClient)
    restclients/*Api.java                  @HttpExchange interfaces (≈ Refit interfaces I*API)
    restclients/Rest*Api.java              wrappers: build the client, 404 → null (≈ the .NET *API classes)
    controllers/*Controller.java           one per .NET controller, routes lowercase (Q18)
    controllers/ResiliencyHelper.java      RetryTemplate + fallback (≈ Polly)
    controllers/ErrorPageController.java   ≈ UseExceptionHandler("/Home/Error")
    controllers/ModelState.java            posted values + first error per .NET field name (for the forms)
    controllers/FormBindingAdvice.java     empty string → null (≈ ConvertEmptyStringToNull)
    controllers/PlanningDates.java         DateTime / DateTime? query binding of planningDate
    commands/*.java  models/*.java  viewmodels/*.java  validation/*.java
  src/main/resources/
    application.yml  application-dev.yml  application-prod.yml  logback-spring.xml (verbatim)
    templates/shared/layout.html           ≈ _Layout.cshtml (a parameterized fragment)
    templates/shared/forms.html            ≈ asp-validation-for (the validation-message span)
    templates/shared/validation-scripts.html   ≈ _ValidationScriptsPartial.cshtml
    templates/error.html  templates/<area>/<view>.html   one per .cshtml (19 templates)
    static/lib/**  static/images/**  static/favicon.ico   copied verbatim from wwwroot
    static/dist/**                         built by `pnpm build` (git-ignored)
```

**pom.xml** (parent `spring-boot-starter-parent` 4.2.0, `java.version` 25):

| Dependency | Replaces |
|---|---|
| `spring-boot-starter-webmvc` | ASP.NET Core MVC (`RestClient` and the HTTP Interface clients are part of `spring-web`, which it brings along) |
| `spring-boot-starter-thymeleaf` | Razor |
| `spring-boot-starter-validation` | DataAnnotations on the view models |
| `spring-boot-starter-actuator` | `AddHealthChecks()` without checks: `/hc` is UP as soon as the app runs |
| `nl.pitstop:pitstop-infrastructure-messaging` | `Pitstop.Infrastructure.Messaging`, which the .NET WebApp references for the `Command` base of its 4 commands; used for the `Command` marker interface only (kept, Step 4 review 2026-11-26; dropping it is a cheap Phase 11 cleanup, and a local build would no longer need `scripts/install-messaging-lib.sh`) |
| the OpenTelemetry logging dependencies from [W1](#w1-project-files) | Serilog |
| test: `spring-boot-starter-test` + `spring-boot-starter-webmvc-test` | MSTest + Moq |

Not used: `spring-boot-restclient` (see [WB4](#wb4-http-interface-clients--refit)), webjars, Thymeleaf dialects (no Layout Dialect), Spring Security. `RetryTemplate` is in `spring-core`. The front-end has one dev dependency, `vite` (`^8.1.6`, as in .NET), installed with pnpm 12.

### WB2. Razor → Thymeleaf

| Razor | Thymeleaf | Notes |
|---|---|---|
| `_ViewStart` + `Layout = "_Layout"` + `@RenderBody()` | Each view's `<html th:replace="~{shared/layout :: layout(title='...', content=~{::content}, scripts=~{})}">`, with its body in `<th:block th:fragment="content">` | No Layout Dialect: the layout is a fragment with parameters. |
| `ViewData["Title"] = "..."` | the `title` parameter | About sets none in .NET, so `title=''` → `<title> - Pitstop</title>`. |
| `@section Scripts { ... }` + `@RenderSection("Scripts", required: false)` | the `scripts` parameter: `~{shared/validation-scripts :: scripts}` or `~{}` | |
| `@model T` + `@Model.X` | `new ModelAndView("area/view", "model", viewModel)` + `${model.x}` | Keep the view-model classes; name the attribute `model`, so the templates read like the Razor. |
| `@await Html.RenderPartialAsync("_X")` | `th:replace="~{shared/x :: fragment}"` | |
| `<environment names="Development">` | `th:if="${@environment.matchesProfiles('dev')}"` | The dev profile is .NET's Development. |
| `asp-controller`/`asp-action`/`asp-route-*` on `<a>`/`<form>` | `th:href="@{/area/action(param=${...})}"`, `th:action="@{...}"` | Lowercase paths (Q18). `@{/x/details/{id}(id=${...})}` for a route segment, `@{/x/details(licenseNumber=${...})}` for a query string: copy what .NET generates (`Url.Action` puts `id` in the route, every other value in the query string). |
| `Url.Action(...)` inside `onclick="location.href = '...'"` | `th:onclick="\|location.href = '@{...}'\|"` | Thymeleaf escapes `'` as `&#39;` in the attribute; the browser decodes it. |
| `@x` (HTML-encoded) | `th:text="${x}"` | Razor also encodes `+` (`&#x2B;`) and `'` (`&#x27;`); Thymeleaf writes them literally. Same DOM. |
| `@date.ToString("dd-MM-yyyy")` | `${#temporals.format(date, 'dd-MM-yyyy')}` | |
| `@nullableDateTime` (implicit `ToString()`) | `${#temporals.format(x, 'MM/dd/yyyy HH:mm:ss')}` | The .NET container runs in the invariant culture, whose general format is `MM/dd/yyyy HH:mm:ss`. |
| `DateTime.Now` in a view | the controller passes `today` from the injected `Clock` | Testable, same value. |
| `asp-append-version="true"` | Spring's resource chain with the content strategy on `/dist/**` (`spring.web.resources.chain.strategy.content`) | `/dist/css/main.min-<md5>.css` instead of `main.min.css?v=<sha256>`; Spring has no query-string version strategy. |
| `asp-fallback-*` (CDN fallback) | the `<meta>` + `<script>` snippets that the tag helpers generate, copied verbatim from the rendered .NET HTML | Keeps Q5 faithful, including the switch to the local Bootstrap 4.1.3 when the CDN is down (accepted 2026-11-26). |
| `@Html.AntiForgeryToken()` (implicit in `<form method="post">`) | nothing | .NET emits the token but never validates it ([Q59](quirks-backlog.md#q59-anti-forgery-token-is-emitted-but-never-validated)). |

### WB3. Forms: names, ids, values and messages like the tag helpers

The UI test fills `[name="Customer.Name"]` and selects `#SelectedCustomerId`, so the inputs need the **.NET names and ids** (`name="Customer.Name"`, `id="Customer_Name"`). Thymeleaf's `th:field` would produce Spring's property paths (`customer.name`), so the forms write the attributes out:

- **Binding.** Spring binds the PascalCase names onto the Java properties (`Customer.Name` → `customer.name`; its property lookup also tries the decapitalized name). The form models are mutable JavaBeans (setters), bound with `@Valid @ModelAttribute("model") X inputModel, BindingResult bindingResult`.
- **`ModelState`** (a small helper, named after ASP.NET's `ModelStateDictionary`, available to the templates as `${modelState}`) gives each input what the tag helpers use: the posted ("attempted") value after a POST, else the model value; and the first error per field, keyed by the .NET field name. A binding failure gets .NET's text `The value 'x' is not valid for <display name>.` (`@Display(name = ...)` carries the `[Display]` name, for this one message).
- **The validation span** (`shared/forms :: validationMessage('Customer.Name')`) renders exactly what `asp-validation-for` does: `field-validation-valid` and empty, or `field-validation-error` with the message; `data-valmsg-for`/`data-valmsg-replace` let jQuery's unobtrusive validation write its client-side messages into it. Inputs with an error get `input-validation-error` (`th:classappend`), hidden inputs included.
- **`data-val-*` attributes.** Thymeleaf does not generate them, so each input carries the literal attributes that the .NET HTML shows (`data-val="true" data-val-required="The Name field is required."`, `data-val-email`, `data-val-regex` + `data-val-regex-pattern`). Copy them **from the rendered .NET HTML**, not from the C#: non-nullable value types get an implicit `data-val-required` ("The Date field is required." on hidden fields), nullable ones (`DateTime?`) get none. A test asserts that the client-side regex equals the server-side `Vehicle.LICENSE_NUMBER_PATTERN`.
- **Empty strings.** ASP.NET binds an empty or whitespace-only value as `null` (`ConvertEmptyStringToNull`); `FormBindingAdvice` registers a `String` editor that does the same. So `@NotNull` plays `[Required]`, and `@Pattern`/`@EmailAddress` skip a missing value, as the DataAnnotations do.
- **Struct defaults (verified against .NET).** A non-nullable `DateTime`/`Guid` that is **not posted at all** keeps its default (`DateTime.MinValue`, `Guid.Empty`) and is valid; a value posted **empty** or unreadable is a binding error ("The value '' is invalid."). Give such fields that default as their initial value (`private LocalDateTime date = DATE_TIME_MIN_VALUE;`) and `@NotNull(message = "The value '' is invalid.")`: Spring leaves a missing field alone and binds an empty one as `null`. (One corner stays different: see Q39.)
- **DataAnnotations → Bean Validation:**

  | DataAnnotation | Bean Validation | Notes |
  |---|---|---|
  | `[Required]` | `@NotNull(message = "The <Display> field is required.")` | `@NotNull`, not `@NotBlank`: the editor above already turned blanks into `null`. |
  | `[Required(ErrorMessage = "x")]` | `@NotNull(message = "x")` | |
  | `[RegularExpression(p, ErrorMessage = m)]` | `@Pattern(regexp = "(?U)" + p, message = m)` | Full match, like .NET; `(?U)` for Unicode `\d` (cf. Q36). |
  | `[EmailAddress]` | the hand-written `@EmailAddress` (`validation/`) | .NET's check is minimal (one `@`, not first or last, no CR/LF); Bean Validation's `@Email` is stricter. |
  | nested model | `@Valid` on the property | ASP.NET validates nested objects by itself. |

- **Re-rendering a select** after a POST: mark the option whose value equals the posted value as selected (Thymeleaf writes `selected="selected"` after `value`, .NET before it: same DOM).

### WB4. HTTP Interface clients (≈ Refit)

- The Refit interface becomes an interface with `@GetExchange`/`@PostExchange`/`@PutExchange` and `@PathVariable`/`@RequestBody`. Paths are relative to the base URL `http://<host:port>/api`, from `pitstop.api-service-locations.*` (≈ `APIServiceLocations`; env `PITSTOP_APISERVICELOCATIONS_CUSTOMERMANAGEMENTAPI` etc.).
- The .NET wrapper class (`CustomerManagementAPI : ICustomerManagementAPI`) becomes `RestCustomerManagementApi implements CustomerManagementApi`: it builds the proxy (`HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient)).build().createClient(...)`) and maps a 404 to `null` **only where .NET does** (the "get one" calls: `catch (HttpClientErrorException.NotFound ex) { return null; }`). Lists, POSTs and PUTs let every error status through. The controllers depend on the interface; the wrapper is the only bean that implements it.
- Refit's `ApiException` ≈ `RestClientResponseException` (any error status); `HttpRequestException` ≈ `ResourceAccessException` (connection errors). Read an error body with the JSON mapper (`jsonMapper.readValue(ex.getResponseBodyAsString(), BusinessRuleViolation.class)` for the 409).
- **`RestClient.Builder`:** Boot 4 auto-configures one only in the `spring-boot-restclient` module (not in the library list), so `RestClientConfiguration` declares a **prototype** builder: each client sets its own base URL (≈ `AddHttpClient<I, T>()`). It uses Boot's `JsonMapper` (unknown properties ignored, like Newtonsoft) and the JDK HTTP client with .NET's default 100 s timeout.
- Don't port dead client methods (Q11: `POST /workshopplanning/{date}` has no endpoint, and Q6: its `RegisterPlanning` command); leave a comment where they were.

### WB5. Polly → `RetryTemplate` + fallback (`ResiliencyHelper`)

.NET: `Policy.Handle<Exception>(log warning).RetryAsync(5)`, wrapped in `Policy<IActionResult>.Handle<Exception>().FallbackAsync(offlineView, log error)`. Java (Spring Framework 7 core, `org.springframework.core.retry`):

```java
RetryTemplate retryTemplate = new RetryTemplate(RetryPolicy.builder()
        .maxRetries(5)            // RetryAsync(5): 1 attempt + 5 retries
        .delay(Duration.ZERO)     // RetryAsync waits nothing; RetryTemplate's default is 1 s
        .build());
try {
    return retryTemplate.execute(() -> {
        try { return action.get(); }
        catch (RuntimeException ex) { log.warn("... Polly will retry. Exception: {}", ex.getMessage()); throw ex; }
    });
} catch (RetryException ex) {
    log.error("... Polly will fallback. Exception: {}", ex.getLastException(), ex.getLastException());
    return fallbackResult;       // the area's Offline view
}
```

- The warning is logged inside the attempt (not in a `RetryListener`), so it appears for **every** failed attempt, the last one included, exactly like Polly's predicate: 6 warnings + 1 error per failed request.
- The **whole action** is retried, so a failing POST is sent up to 6 times ([Q60](quirks-backlog.md#q60-retries-re-send-posts-and-turn-permanent-errors-into-offline)), and exceptions from the controller's own code (a `null` from a 404 → NPE) are retried too. Exceptions **while rendering** the view are outside the helper in both stacks (the action returns a view, which is rendered later), so they end on the error page ([WB6](#wb6-error-handling)).
- Each controller creates its own helper with its own logger (as .NET), so the lines carry the controller's name. Keep the .NET texts (including "occured" and "Polly"), so both stacks read the same in Seq.

### WB6. Error handling

- `UseExceptionHandler("/Home/Error")` → `ErrorPageController implements ErrorController` on `/error`: a status ≥ 500 renders the `error` view (`Views/Shared/Error.cshtml`), anything else returns the status with an empty body (ASP.NET's 404 for an unknown URL is empty). Boot's `BasicErrorController` is not usable here: it negotiates on `Accept`, so a non-browser client gets JSON, which fails (empty 500) when the failed view had already set `text/html`.
- `spring.thymeleaf.servlet.produce-partial-output-while-processing: false`: render the whole page before sending it, so a template that fails halfway (`model.customer.name` on `null`) leaves no half page behind and the error page can replace it (Razor buffers too).
- Not ported: `UseHsts()` (HTTP only), `UseDeveloperExceptionPage()`/`UseBrowserLink()` (Development only; the dev profile shows the same error page as prod).

### WB7. Model binding of query parameters and routes

- .NET action parameters `DateTime? planningDate` / `DateTime planningDate` never fail: missing or unreadable → `null` / `DateTime.MinValue`, and the actions don't check `ModelState`. Spring answers 400 for a typed parameter it cannot convert, so bind as `String` and parse (`PlanningDates.parseOrNull` / `parseOrMinValue`). ISO forms only: a platform difference ([Q64](quirks-backlog.md#q64-webapp-date-and-time-binding-accepts-fewer-notations)).
- `{id?}` of the default route: accept both `/customermanagement/details/{id}` and `?id=`.
- Routes: `@GetMapping({"", "/index"})` for `Index` (`/customermanagement` and `/customermanagement/index`), and `/` plus `/home[/index]` for Home. Actions without `[HttpGet]` (e.g. `WorkshopManagement.Error`) → `@RequestMapping` (all methods).
- Parameter and form-field names are case-sensitive in Spring (`?planningdate=` is ignored), case-insensitive in ASP.NET (Q18).

### WB8. Front-end assets (Vite + pnpm in a Maven project)

- `package.json`, `pnpm-lock.yaml`, `vite.config.js` and `Assets/` live next to the `pom.xml`. `vite.config.js` is the .NET one with `outDir: '../src/main/resources/static/dist'` (relative to `root: './Assets'`) and `import.meta.dirname`; it writes the fixed names `dist/js/main.min.js` and `dist/css/main.min.css` that the layout links to.
- **Maven does not run pnpm** (no frontend plugin): the Dockerfile and the developer do. Local flow: `pnpm install && pnpm build`, then `mvn spring-boot:run` (or `mvn package`). Without the build the pages still work; only `site.css` (body padding, table colors) is missing.
- `static/dist/` is git-ignored (one source of truth: `Assets/`; accepted 2026-11-26). `.dockerignore` excludes it, `node_modules/` and `target/`.
- `wwwroot/lib/**`, `wwwroot/images/**` and `favicon.ico` are copied verbatim into `src/main/resources/static/` (verified byte-identical, including the local Bootstrap **4.1.3** of Q5).
- `pnpm audit` after every dependency change, locally (or in CI), not in the image build (see [conventions: toolchain](conventions.md#1-toolchain)). Phase 9 result (pnpm 12.11.2, vite 8.3.8 and its transitive dependencies): "No known vulnerabilities found".

### WB9. Dockerfile (three stages)

```dockerfile
FROM node:26-slim AS assets                 # Node 26 + pnpm 12 = the .NET Dockerfile's NODE_VERSION/PNPM_VERSION
RUN npm install -g pnpm@12                  # Node 25+ has no Corepack; this is the only npm call
WORKDIR /build
COPY package.json pnpm-lock.yaml ./
RUN pnpm install --frozen-lockfile
COPY vite.config.js ./
COPY Assets ./Assets
RUN pnpm build                              # → /build/src/main/resources/static/dist

FROM pitstop-java-sdk-base:1.0 AS build
WORKDIR /build/app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
COPY --from=assets /build/src/main/resources/static/dist ./src/main/resources/static/dist
RUN mvn -B package -DskipTests

FROM pitstop-java-runtime-base:1.0
COPY --from=build /build/app/target/*.jar app.jar
EXPOSE 7005
HEALTHCHECK --interval=30s --timeout=3s --retries=1 CMD curl --silent --fail http://localhost:7005/hc || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]
```

`--frozen-lockfile` installs exactly what `pnpm-lock.yaml` pins; the .NET image has no pnpm lockfile and resolves the versions anew on every build ([Q63](quirks-backlog.md#q63-unpinned-front-end-build-in-the-net-image)). The compose entry waits for the three APIs to be healthy (not in .NET, which uses a plain `depends_on`); the WebApp itself would start without them.

### WB10. Tests

- `@WebMvcTest(XController.class)` per controller, with `@MockitoBean` for the API interfaces (and `@Import(FixedClockConfiguration.class)` for "today"). Cover: happy paths with the command contents (`ArgumentCaptor`), redirects (`redirectedUrl`), invalid forms (the .NET messages in the HTML, no API call), the 409 on the New view (no retry: `times(1)`), the 404 → `null` handling, and the Offline fallback (`times(6)`).
- MockMvc has no servlet error dispatch: a view that fails while rendering surfaces as an exception (`assertThatThrownBy(...).hasMessageContaining("model.customer.name")`); `ErrorPageController` is unit-tested directly.
- REST clients against `MockRestServiceServer.bindTo(builder)`: URLs, JSON in both directions (camelCase, `customerInfo`/`vehicleInfo`), and which calls map a 404 to `null`.
- `UiTestElementIdsTest` renders every page the UI test visits and asserts the `#PageTitle` texts and every selector of `src/UITest/PageModel` (the Phase 10 safety net, see [WB13](#wb13-the-ui-test-contract-element-ids)).
- `ResiliencyHelperTest`: 6 attempts, no delay, 6 warnings + 1 error.

### WB11. Verify

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 25)
cd web-app && pnpm install && pnpm audit && pnpm build && mvn test
docker build -t pitstop-java/webapp:1.0 .
docker run -d --name webapp --network pitstop-java_default -e SPRING_PROFILES_ACTIVE=prod -p 7005:7005 pitstop-java/webapp:1.0
# register customer → vehicle → plan a job today → finish it; a conflicting plan shows "Unable to register: ..."
# docker compose stop <api> → that area shows its Offline view; docker compose start <api>
```

**.NET ground truth:** run the .NET image next to the Java stack and diff the pages:

```bash
docker run -d --name dotnet-webapp-ref --network pitstop-java_default -p 7006:7005 \
  -e ASPNETCORE_ENVIRONMENT=Production pitstop/webapp:1.0
diff <(curl -s localhost:7006/CustomerManagement) <(curl -s localhost:7005/customermanagement)
```

Its Production appsettings use the compose service names (`customermanagementapi:5100`, ...), which resolve to the Java APIs. Normalize whitespace, link casing and the cache-busting suffix before you diff, and compare DOMs rather than bytes ([WB12](#wb12-known-differences-from-the-net-webapp)).

- **Reads only.** The .NET WebApp sends PascalCase JSON with `Item1/2/3` tuples, which the Java APIs do not understand ([ADR-0012](adr/0012-idiomatic-java-wire-format.md)), so its writes fail: a register ends in the Offline view, a plan gets an API 500 that the WebApp swallows ([Q56](quirks-backlog.md#q56-plan-job-api-errors-other-than-409-are-swallowed)).
- **Invalid-form POSTs are safe** (they never reach an API) and are the best way to compare the validation output.
- Phase 9 result: all 20 GET pages identical (statuses included; the two unknown-id details pages are a 500 with the error page in both, an unknown URL an empty 404 in both); of 12 invalid-form POSTs, 10 identical, plus the two known differences Q64 (time notations) and the posted-empty hidden field of Q39.

### WB12. Known differences from the .NET WebApp

None of them changes a flow; the UI test reads the DOM.

| Difference | Why |
|---|---|
| Links and routes are lowercase (`/customermanagement/details/{id}`; .NET `/CustomerManagement/Details/{id}`) | Plan decision (Q18): Spring matching is case-sensitive. Also accepting PascalCase URLs (`PathPatternParser.setCaseSensitive(false)`, about 5 lines) was declined in the Step 4 review (2026-11-26). |
| Cache busting `main.min-<md5>.css` (file name) instead of `main.min.css?v=<sha256>` | Spring's resource chain has no query-string version strategy; the content strategy is the counterpart of `asp-append-version`. The files on disk keep their fixed names. |
| "Version: 1.0.0" (Maven project version, resource-filtered from the pom) instead of "Version: 1.0.0.0" (.NET assembly version) | The artifact version is the Java counterpart of the entry-assembly version (accepted 2026-11-26). |
| No `__RequestVerificationToken` field and no antiforgery cookie | .NET never validates them ([Q59](quirks-backlog.md#q59-anti-forgery-token-is-emitted-but-never-validated)). |
| HTML serialization: `+`/`'` not entity-encoded, `&#39;` inside `onclick`, `selected` and appended `class` written last | Thymeleaf's serializer; the DOM is the same. |
| `GET` on a POST-only action → 405 (.NET: 404) | [Q66](quirks-backlog.md#q66-get-on-a-post-only-action-404-net-vs-405-spring). |
| Time fields and `planningDate` accept ISO notations only | [Q64](quirks-backlog.md#q64-webapp-date-and-time-binding-accepts-fewer-notations). |
| A **posted-empty** hidden `Date`/`Id` re-renders the Cancel link as `?planningDate=&jobId=` (.NET: `0001-01-01` / `00000000-...`) | Struct default vs `null` ([Q39](quirks-backlog.md#q39-missing-nested-objects-in-a-command-body)); only reachable with a hand-crafted POST. |
| `/dist/.vite/manifest.json` is served (.NET: 404) | Vite writes it (`manifest: true`, kept from the .NET config) and Spring serves everything under `static/`. Harmless. |
| `UseHsts()`, BrowserLink and the developer exception page are not ported | HTTP only; Development-only tooling. |
| `static/dist` is git-ignored (.NET commits `wwwroot/dist`) | Build output, rebuilt by Docker and `pnpm build` (accepted 2026-11-26). |
| Own prototype `RestClient.Builder` bean | Boot 4's auto-configured builder lives in `spring-boot-restclient`, which is not in the library list ([WB4](#wb4-http-interface-clients--refit)). |

### WB13. The UI-test contract (element ids)

Built from `src/UITest/PageModel`. Every row is asserted by `UiTestElementIdsTest` (MockMvc, mocked APIs), was checked in the HTML of the running container during the Phase 9 flow, and is present with the same id, name and text in the .NET reference HTML.

| Page object | Java template | Selectors and texts |
|---|---|---|
| `MainMenu` | `shared/layout.html` (every page) | `#MainMenu.Home`, `#MainMenu.CustomerManagement`, `#MainMenu.VehicleManagement`, `#MainMenu.WorkshopManagement`, `#MainMenu.About` |
| `HomePage` | `home/index.html` | `#PageTitle` = "Pitstop - Garage Management System" |
| `AboutPage` | `home/about.html` | `#PageTitle` = "About Pitstop" |
| `CustomerManagementPage` | `customermanagement/index.html` | `#PageTitle` = "Customer Management - overview"; `#RegisterCustomerButton`; `//td[contains(text(), name)]` |
| `RegisterCustomerPage` | `customermanagement/new.html` | `#PageTitle` = "Customer Management - register customer"; `[name="Customer.Name"]`, `.Address`, `.PostalCode`, `.City`, `.TelephoneNumber`, `.EmailAddress`; `#SubmitButton`; `#CancelButton` |
| `CustomerDetailsPage` | `customermanagement/details.html` | `#PageTitle` = "Customer Management - details"; `#BackButton` |
| `VehicleManagementPage` | `vehiclemanagement/index.html` | `#PageTitle` = "Vehicle Management - overview"; `#RegisterVehicleButton`; `//td[contains(text(), licenseNumber)]` |
| `RegisterVehiclePage` | `vehiclemanagement/new.html` | `#PageTitle` = "Vehicle Management - register vehicle"; `[name="Vehicle.LicenseNumber"]`, `.Brand`, `.Type`; `#SelectedCustomerId` with an option **labelled** with the customer name; `#SubmitButton`; `#CancelButton` |
| `VehicleDetailsPage` | `vehiclemanagement/details.html` | `#PageTitle` = "Vehicle Management - details"; `#BackButton` |
| `WorkshopManagementPage` | `workshopmanagement/index.html` | `#PageTitle` = "Workshop Management - overview"; `#RegisterMaintenanceJobButton` (today and later only); `//td[contains(text(), description)]` |
| `RegisterMaintenanceJobPage` | `workshopmanagement/new.html` | `#PageTitle` = "Workshop Management - schedule maintenance"; `[name="StartTime"]`, `[name="EndTime"]`, `[name="Description"]`; `#SelectedVehicleLicenseNumber` with an option whose **value** is the license number; `#SubmitButton`; `#CancelButton`; on a 409: `.alert-danger label` = "Unable to register: &lt;API message&gt;" |
| `MaintenanceJobDetailsPage` | `workshopmanagement/details.html` | `#PageTitle` = "Workshop Management - details"; `#JobStatus` with exactly "Planned" or "Completed"; `#CompleteButton` (only while not completed); `#BackButton` |
| `FinishMaintenanceJobPage` | `workshopmanagement/finish.html` | `#PageTitle` = "Workshop Management - finish maintenance job"; `[name="ActualStartTime"]`, `[name="ActualEndTime"]`, `[name="Notes"]`; `#CompleteButton`. Its `CancelAsync` clicks `#CancelButton`, which this page does not have, in either stack: the link is `#BackButton` ([Q62](quirks-backlog.md#q62-ui-test-the-finish-page-object-clicks-a-nonexistent-cancelbutton)); the Java page object's `cancel()` clicks `#BackButton` (decided 2026-11-26) |

The 409 message was checked live in Java ("Unable to register: Only 1 maintenance job can be executed on a vehicle during a certain time-slot."); in .NET only the template could be compared, because a .NET plan cannot reach the Java API's business rules ([WB11](#wb11-verify)).

## UI test recipe

> Written in Phase 10. Reference: [`ui-test/`](../ui-test/).

The recipe for porting the end-to-end UI test: a standalone Maven project that drives the running WebApp with Playwright for Java. It has no production code and no Spring.

### UT1. Project layout

```
ui-test/
  pom.xml          parent spring-boot-starter-parent (version management only), Playwright pinned
  src/test/java/nl/pitstop/uitest/
    ScenarioTests.java          @Tag("e2e"); the scenario full_MaintenanceJob_Process
    TestConstants.java          .NET values as defaults, overridable (UT4)
    DatabaseCleaner.java        the statements of scripts/clear-databases.sql over JDBC
    pagemodel/PitstopApp.java   Playwright + browser + page (AutoCloseable)
    pagemodel/MainMenu.java
    pagemodel/pages/**          one class per .NET page object, same sub-folders in lowercase
    testutils/TestDataPrimitives.java   copy, as in every service
    *Test.java                  offline guard tests (no tag)
```

Everything is in `src/test/java`, like the .NET UITest project, which is a test project too. The packages mirror `Pitstop.UITest.PageModel.Pages.*` (`pagemodel.pages.customermanagement`, ...).

### UT2. Playwright .NET → Java

| .NET (Microsoft.Playwright) | Java (`com.microsoft.playwright`) | Notes |
|---|---|---|
| `await Playwright.CreateAsync()` | `Playwright.create()` | The Java API is synchronous, so no `Async` suffixes and no `await`. |
| `playwright.Chromium.LaunchAsync(new BrowserTypeLaunchOptions { Channel, Headless })` | `playwright.chromium().launch(new BrowserType.LaunchOptions().setChannel(..).setHeadless(..))` | Options are fluent setters. |
| `page.ClickAsync(sel)`, `FillAsync`, `SelectOptionAsync`, `QuerySelectorAsync` | `page.click(sel)`, `fill`, `selectOption`, `querySelector` | Kept selector-based (not locators): `click` takes the first match, a locator would fail on an ambiguous selector. |
| `SelectOptionAsync(sel, new SelectOptionValue { Label = x })` | `selectOption(sel, new SelectOption().setLabel(x))` | |
| `SelectOptionAsync(sel, "value")` | `selectOption(sel, "value")` | Matches the value or the label. |
| `IAsyncDisposable` / `DisposeAsync` | `AutoCloseable` / `close()` | `try (PitstopApp app = ...)` works too. |
| `Activator.CreateInstance(typeof(T), this)` | `createPage(HomePage::new)` (a `Function<PitstopApp, T>`) | No reflection. |
| Tuple `(PitstopPage page, string pageTitle)` | record `PitstopPage.ActivePageTitle` | Named, as everywhere in the port. |
| `[TestClass]`, `[TestInitialize]`, `[TestMethod]` | `@Tag("e2e")` class, `@BeforeEach`, `@Test` | Test name `Full_MaintenanceJob_Process` → `full_MaintenanceJob_Process` (conventions §13). |
| `Guid.NewGuid().ToString("N")` | `UUID.randomUUID().toString().replace("-", "")` | |
| `Microsoft.Data.SqlClient` + `ExecuteNonQueryAsync` | `DriverManager.getConnection` + `Statement.execute` | `execute`, not `executeUpdate`: a false `IF DB_ID(...)` returns no update count. |

The page objects return the next page object without waiting for the navigation, as in .NET. That is safe because Playwright's next action on the new page auto-waits for its selector. The exception is `querySelector` (used by `getJobStatus`, `isActive`, `getErrorMessage`), which does not wait; in the scenario it always follows a click that has already waited for the navigation.

### UT3. Selectors

Take every selector, field name and page title from the .NET page objects verbatim; they are the contract that [WB13](#wb13-the-ui-test-contract-element-ids) pins on the WebApp side. Escape the dot in the menu ids (`#MainMenu\\.Home` in a Java string). Hard-coded URLs must be lowercase (Q18); the scenario has none, it only clicks. The one deliberate difference is `FinishMaintenanceJobPage.cancel()`, which clicks `#BackButton` instead of the nonexistent `#CancelButton` (Q62).

### UT4. Configuration

.NET hard-codes the start URL, the connection string and the browser. Java keeps those values as defaults in `TestConstants`, each one overridable with a system property or an environment variable (the property wins):

| Setting | System property | Environment variable | Default |
|---|---|---|---|
| Start URL | `pitstop.uitest.start-url` | `PITSTOP_UITEST_STARTURL` | `http://localhost:7005` |
| JDBC URL | `pitstop.uitest.sql-url` | `PITSTOP_UITEST_SQLURL` | `jdbc:sqlserver://localhost:1434;encrypt=true;trustServerCertificate=true` |
| SQL user / password | `pitstop.uitest.sql-username` / `pitstop.uitest.sql-password` | `PITSTOP_UITEST_SQLUSERNAME` / `PITSTOP_UITEST_SQLPASSWORD` | `sa` / the demo password (B2) |
| Headless | `pitstop.uitest.headless` | `PITSTOP_UITEST_HEADLESS` | `true` (.NET: `false`, Q69) |
| Browser channel | `pitstop.uitest.browser-channel` | `PITSTOP_UITEST_BROWSERCHANNEL` | empty = Playwright's Chromium (.NET: `msedge`, Q69) |

Surefire passes `-D` properties from the `mvn` command line on to the test JVM, so `mvn test -Dgroups=e2e -Dpitstop.uitest.headless=false` works.

### UT5. Running

```bash
cd ui-test
mvn exec:java@install-browsers   # once per Playwright version: installs Chromium (~100 MB, in Playwright's cache folder, e.g. ~/Library/Caches/ms-playwright on macOS)
mvn test                         # offline guard tests only (the e2e scenario is excluded)
mvn test -Dgroups=e2e            # the scenario, against a running stack (scripts/start-solution.sh)
```

- Surefire sets `PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD=1`. Otherwise `Playwright.create()` would download Chromium, Firefox and WebKit on first use. A missing browser fails with Playwright's "Executable doesn't exist ... install" message.
- The pom excludes the `e2e` tag by default; the `e2e` profile is activated by any `-Dgroups=...` and lifts that exclusion. Without it, `-Dgroups=e2e` combined with the default exclusion would run nothing.
- The offline guard tests: `DatabaseCleanerTest` (the statements equal `scripts/clear-databases.sql`), `TestDataPrimitivesTest` (every generated license number passes the VehicleManagementAPI regex) and `TestConstantsTest`.

### UT6. Verify

The scenario cleans all databases first, so it can run repeatedly against the same stack. After a run, the databases hold exactly one customer, one vehicle and one finished job (with actual times and notes), the event store holds 3 events, and the finished job has been replicated to `Invoicing`.
