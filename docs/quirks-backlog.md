# Quirks backlog

The Java port is a **faithful port**: it reproduces the behavior of the .NET version, including its bugs and oddities ("quirks"), so both versions can be compared one-to-one. Every quirk is listed here with its status in Java and a suggested fix. Fixing them is optional and happens after parity (Phase 11), one item at a time, each with a behavior-change note or ADR.

In the code, a ported quirk is marked with a comment that carries its id, e.g. `// Faithful port: quirk Q27`.

All .NET paths are relative to the root of the original .NET repository (`src/...`). Each item was verified against the .NET source (state of 2026-11-26).

## Status values

| Status | Meaning |
|---|---|
| ported | Java behaves like .NET, on purpose. |
| fixed in Java | Java deliberately behaves correctly; .NET does not. |
| fixed by platform | Java behaves correctly as a side effect of how Spring/Java works. |
| platform difference | Behavior differs because of Java/Spring; nothing to port. |
| not ported | Dead or unused .NET code that is left out. |
| omitted, with comment | Left out of the Java code, with a comment where it would have been. |
| to decide | Found during verification; the porting phase decides (default: ported). |
| todo | Backlog item for the Java port itself (not a .NET quirk). |

## Overview

| # | Quirk | Java status | Phase |
|---|---|---|---|
| [Q1](#q1-smtp-uses-literal-credentials) | SMTP sends the literal strings `_username`/`_password` instead of the configured credentials | fixed in Java (2026-11-26) | 7, 8 |
| [Q2](#q2-finishing-an-unknown-job-returns-500) | Finishing an unknown (or already finished) job returns 500 instead of 404 (or 409) | fixed in Java (2026-11-26) | 6 |
| [Q3](#q3-timeservice-fires-24h-after-start) | TimeService fires 24h after start, not at midnight | ported | 2 |
| [Q4](#q4-vehicledtoownerid-never-filled) | `VehicleDTO.OwnerId` is never filled | ported | 6, 9 |
| [Q5](#q5-bootstrap-3-cdn-with-bootstrap-4-fallback) | Bootstrap 3 CDN with a local Bootstrap 4.1.3 fallback | ported (accepted 2026-11-26) | 9 |
| [Q6](#q6-registerplanning-command-without-an-endpoint) | `RegisterPlanning` command without an endpoint | ported (API); omitted, with comment (WebApp) | 6, 9 |
| [Q7](#q7-fragile-invoiceid) | InvoiceId uses 12-hour `hh` and `Substring(0, 4)` | fixed in Java (2026-11-26) | 8 |
| [Q8](#q8-messages-are-published-non-persistent) | Messages are published non-persistent | ported | 0 |
| [Q9](#q9-transient-registrations-re-initialize-per-resolve) | Transient registrations: DB init and RabbitMQ connection per resolve | fixed by platform | 3–6 |
| [Q10](#q10-vehicle-api-swagger-ui-label-says-customermanagement) | Vehicle API Swagger UI label says "CustomerManagement" | fixed in Java (2026-11-26) | 4 |
| [Q11](#q11-webapp-client-declares-a-nonexistent-endpoint) | WebApp client declares a nonexistent `POST /workshopplanning/{date}` | omitted, with comment | 9 |
| [Q12](#q12-rabbitmq-connect-retry-never-retries) | Polly retry around an async lambda never retries (RabbitMQ connect) | fixed in Java | 0 |
| [Q13](#q13-unacknowledged-messages-on-false-or-exception) | Callback returning `false` (or throwing): message neither acked nor nacked | ported | 0 |
| [Q14](#q14-workers-ack-every-failed-message) | Workers ack on every exception, so failed messages are lost | ported | 5, 7, 8 |
| [Q15](#q15-save-and-publish-without-outbox) | Save + publish without outbox (dual write): event store, Customer and Vehicle APIs | ported | 3, 4, 6 |
| [Q16](#q16-net-runtime-images-lack-curl) | .NET runtime images lack `curl`, so the HEALTHCHECK fails | fixed in Java | 0 |
| [Q17](#q17-rabbitmq-automatic-recovery) | RabbitMQ automatic recovery: set explicitly in the publisher only | platform difference | 0 |
| [Q18](#q18-route-case-sensitivity) | Route matching: case-insensitive (ASP.NET) vs case-sensitive (Spring) | platform difference | 3, 4, 6, 9 |
| [Q19](#q19-single-host-handler-constructors-drop-the-host) | Single-host handler constructors drop the host (unused) | not ported | 0 |
| [Q20](#q20-timeservice-computes-passedday-but-never-uses-it) | TimeService computes `passedDay` but never uses it | not ported | 2 |
| [Q21](#q21-mail-failures-are-swallowed-and-logged-as-sent) | Mail failures are swallowed and logged as sent | ported | 7, 8 |
| [Q22](#q22-eventhandler-dbcontext-is-poisoned-by-a-failed-save) | EventHandler's long-lived `DbContext` is poisoned by a failed save | platform difference | 5 |
| [Q23](#q23-finish-endpoint-ignores-the-route-jobid) | Finish endpoint ignores the `jobId` in the route | ported | 6 |
| [Q24](#q24-timeservice-ignores-stop) | TimeService ignores stop | platform difference | 2 |
| [Q25](#q25-messaging-configuration-uses-shared-static-fields) | Messaging configuration uses shared static fields | not ported | 0 |
| [Q26](#q26-invoice-amount-column-overflows-at-1000) | Invoice `Amount` column overflows at € 1000 | ported | 8 |
| [Q27](#q27-invoice-is-mailed-before-it-is-stored-without-a-transaction) | Invoice is mailed before it is stored, without a transaction | ported | 8 |
| [Q28](#q28-malformed-invoice-html) | Malformed invoice HTML | fixed in Java (2026-11-26) | 8 |
| [Q29](#q29-auditlogservice-reads-the-clock-twice-per-message) | AuditlogService reads the clock twice per message (midnight race) | fixed in Java (2026-11-26) | 1 |
| [Q30](#q30-json-property-names-are-matched-case-sensitively) | Inbound JSON property names: case-insensitive (Newtonsoft) vs case-sensitive (Jackson) | platform difference | 3, 4, 6 |
| [Q31](#q31-skipped-adding-vehicle-goes-to-the-console-only) | EventHandler: "Skipped adding vehicle" goes to the console only | fixed in Java | 5 |
| [Q32](#q32-maintenancejobfinished-handler-logs-skipped-adding) | EventHandler: the `MaintenanceJobFinished` handler logs "Skipped adding maintenance job" | ported | 5 |
| [Q33](#q33-eventhandler-logs-as-workshopmanagementeventhandler) | EventHandler logs as `WorkshopManagementEventhandler` (lowercase "h") | fixed in Java (2026-11-26) | 5 |
| [Q34](#q34-aggregaterootisreplaying-is-dead-code) | `AggregateRoot.IsReplaying` is set but never read | not ported | 6 |
| [Q35](#q35-parallel-jobs-rule-fires-at-3-but-says-more-than-3) | Parallel-jobs rule fires at 3 jobs, but says "more than 3" | ported | 6 |
| [Q36](#q36-license-number-regex-follows-net-semantics) | License-number regex follows .NET semantics (Unicode `\d`, `$` before a final `\n`) | ported | 4, 6 |
| [Q37](#q37-one-job-per-vehicle-rule-is-case-sensitive) | "One job per vehicle" rule compares license numbers case-sensitively | ported | 6 |
| [Q38](#q38-plan-job-location-header-contains-a-type-name) | Plan-job `Location` header contains a type name instead of the date | ported (accepted 2026-11-26) | 6, 9 |
| [Q39](#q39-missing-nested-objects-in-a-command-body) | Missing nested objects in a command body: struct defaults (.NET) vs `null` (Java) | platform difference | 6, 9 |
| [Q40](#q40-unknown-customer-aborts-the-whole-dayhaspassed-run) | NotificationService: an unknown customer aborts the whole `DayHasPassed` run | ported | 7 |
| [Q41](#q41-stale-notification-jobs-are-never-cleaned-up) | NotificationService: stale jobs are never cleaned up | ported | 7 |
| [Q42](#q42-a-failed-dayhaspassed-publish-terminates-the-net-timeservice) | A failed `DayHasPassed` publish terminates the .NET TimeService | platform difference (accepted 2026-11-26) | 2 |
| [Q43](#q43-unicode-case-folding-of-three-letters-differs) | License-number regex: Unicode case folding of `ſ`, `ı`, `İ` differs | platform difference | 4, 6 |
| [Q44](#q44-400-text-with-accept-applicationjson) | Vehicle API 400 text with `Accept: application/json`: JSON string (.NET) vs bare text (Java) | platform difference (accepted 2026-11-26) | 4 |
| [Q45](#q45-route-date-notations) | Route date notations: .NET also accepts e.g. `11-26-2026`; Java ISO only | platform difference (accepted 2026-11-26) | 6 |
| [Q46](#q46-get-planning-ignores-an-invalid-date) | `GET /api/workshopplanning/{date}` ignores an invalid date (404 instead of 400) | ported | 6 |
| [Q47](#q47-route-guid-formats) | Route GUID formats: .NET also accepts undashed and braced GUIDs | platform difference | 6 |
| [Q48](#q48-event-store-connect-retry-reports-to-the-console) | Event store's per-request connect retry reports to the console only | fixed in Java | 6 |
| [Q49](#q49-concurrent-creation-of-a-new-planning) | Concurrent creation of a new planning: primary-key violation, unhandled 500 | ported | 6 |
| [Q50](#q50-a-job-can-be-planned-on-another-day-than-its-planning) | A job can be planned on another day than its planning | ported | 6 |
| [Q51](#q51-eventdata-in-a-non-unicode-text-column) | `EventData` in a non-Unicode `text` column mangles non-code-page characters | ported | 6 |
| [Q52](#q52-an-unknown-customer-blocks-invoicing-every-day) | InvoiceService: an unknown customer blocks invoicing, every day | ported | 8 |
| [Q53](#q53-invoice-html-is-not-encoded) | Customer and job data are put into the invoice HTML without encoding | fixed in Java (2026-11-26) | 8 |
| [Q54](#q54-invoice-prints-the-raw-duration) | Invoice specification prints the raw `double` duration | ported | 8 |
| [Q55](#q55-banner-is-sent-as-applicationoctet-stream) | Invoice banner is sent as `application/octet-stream` | ported | 8 |
| [Q56](#q56-plan-job-api-errors-other-than-409-are-swallowed) | WebApp, plan job: every API error except 409 is swallowed and the day is shown | ported | 9 |
| [Q57](#q57-register-vehicle-owner-list-lost-after-a-validation-error) | WebApp, register vehicle: the owner list is empty after a validation error | ported | 9 |
| [Q58](#q58-finish-job-empty-actual-times-pass-validation-then-fail) | WebApp, finish job: empty actual times pass validation, then end in the Offline view | ported | 9 |
| [Q59](#q59-anti-forgery-token-is-emitted-but-never-validated) | WebApp: anti-forgery token emitted but never validated (no CSRF protection) | not ported (accepted 2026-11-26) | 9 |
| [Q60](#q60-retries-re-send-posts-and-turn-permanent-errors-into-offline) | WebApp: retries re-send POSTs and turn permanent errors into "offline" | ported | 9 |
| [Q61](#q61-unknown-ids-error-page-or-offline-page) | WebApp: an unknown id shows the error page or the Offline view, depending on the page | ported | 9 |
| [Q62](#q62-ui-test-the-finish-page-object-clicks-a-nonexistent-cancelbutton) | UI test: the Finish page object clicks a nonexistent `#CancelButton` | ported (WebApp); fixed in the Java UI test (decided 2026-11-26) | 9, 10 |
| [Q63](#q63-unpinned-front-end-build-in-the-net-image) | Unpinned front-end build in the .NET image (no pnpm lockfile; committed `dist` unused) | fixed in Java (accepted 2026-11-26) | 9 |
| [Q64](#q64-webapp-date-and-time-binding-accepts-fewer-notations) | WebApp date/time binding: .NET accepts more notations (`8:00 PM`, ...); Java ISO only | platform difference (accepted 2026-11-26) | 9 |
| [Q65](#q65-webapp-texts-with-typos) | WebApp texts with typos ("verhicle", "occured") | ported | 9 |
| [Q66](#q66-get-on-a-post-only-action-404-net-vs-405-spring) | `GET` on a POST-only action: 404 (.NET) vs 405 (Spring) | platform difference (accepted 2026-11-26) | 9 |
| [Q67](#q67-workshopmanagementnewviewmodelid-is-dead) | `WorkshopManagementNewViewModel.Id` is generated but never used | ported | 9 |
| [Q68](#q68-ui-test-eventprocessingdelay-is-never-used) | UI test: `EventProcessingDelay` is defined but never used (the scenario relies on navigation time) | ported (pending review) | 10 |
| [Q69](#q69-ui-test-hard-codes-a-headed-microsoft-edge) | UI test hard-codes a headed Microsoft Edge (`Channel = "msedge"`, `Headless = false`) | fixed in Java (configurable; default headless Chromium, per plan; pending review) | 10 |
| [Q70](#q70-ui-test-pitstopapp-ignores-its-testrunid) | UI test: `PitstopApp` takes a `testrunId` and ignores it | ported (pending review) | 10 |
| [B1](#b1-maven-vulnerability-scanning) | Maven vulnerability scanning skipped for now | todo | — |
| [B2](#b2-demo-secrets-inline) | Demo secrets inline in config/compose | todo | — |

Q1–Q20 come from the porting plan; Q21–Q28 were found while verifying them against the .NET source (Phase 0); Q29 and up were found while porting the services (the phase that found them is in each section). A status marked "(accepted 2026-11-26)" was confirmed by the architect in a phase review; "(pending review)" follows the porting agent's recommendation and still awaits the architect's decision.

Not a quirk, but worth knowing when the .NET WebApp is used as a reference: it can only **read** from the Java APIs. Its request bodies are PascalCase with `Item1/2/3` tuples, which the Java APIs do not understand (as expected with "no .NET interop", [ADR-0012](adr/0012-idiomatic-java-wire-format.md)); see the [porting guide, WB11](porting-guide.md#wb11-verify).

---

## Quirks from the porting plan

### Q1: SMTP uses literal credentials

- **Description:** Both mail classes receive the configured user name and password (`Email:User`/`Email:Pwd`), store them in `_userName`/`_password`, and then ignore them: the credentials are set to the string literals `"_username"` and `"_password"` (`new NetworkCredential("_username", "_password")`). It works only because MailDev does not check credentials. In fact the literals are never even sent: `SmtpClient` only authenticates when the server advertises `AUTH`, and MailDev 1.1.0 does not (its `EHLO` reply lists only PIPELINING, 8BITMIME, SMTPUTF8 and STARTTLS; verified in Phase 7).
- **.NET:** `src/NotificationService/NotificationChannels/SMTPEmailNotifier.cs` (line 24), `src/InvoiceService/CommunicationChannels/SMTPEmailCommunicator.cs` (line 24); configuration read in `src/NotificationService/Program.cs` and `src/InvoiceService/Program.cs`.
- **Java status:** fixed in Java (2026-11-26). Phases 7 and 8 first ported it (literals, `mail.smtp.auth=false`). Now `SmtpEmailNotifier` (NotificationService) and `SmtpEmailCommunicator` (InvoiceService) use the configured `pitstop.email.user`/`pwd`, and set `mail.smtp.auth=true` only when a user name is configured (non-blank); without one, no credentials are set and auth is off. `spring.mail.*` is still deliberately not used, so Boot's mail auto-configuration stays off.
- **Behavior change:** against MailDev, none. With `mail.smtp.auth=true`, Jakarta Mail (Angus Mail 2.0.5) authenticates only when the server advertises `AUTH` in its `EHLO` reply, and otherwise sends without authenticating, as .NET's `SmtpClient` does. Verified on 2026-11-26 with a fake SMTP server: without `AUTH` advertised, the client goes straight from `EHLO` to `MAIL FROM`; with `AUTH PLAIN LOGIN` advertised, it sends `AUTH LOGIN` first. So the default configuration (`user: mailuser`) keeps working against MailDev. Against an SMTP server that does require auth, Java now logs in with the configured credentials, where .NET would try `_username`/`_password`. Tests: `SmtpEmailNotifierTests` and `SmtpEmailCommunicatorTests` (`constructor_*`).
- **Fix (.NET):** Use the configured credentials (`new NetworkCredential(_userName, _password)`), and set them only when a user name is configured.

### Q2: Finishing an unknown job returns 500

- **Description:** `PUT /api/workshopplanning/{date}/jobs/{jobId}/finish` for a job that does not exist in the planning makes the aggregate throw `MaintenanceJobNotFoundException`. The controller only catches `ConcurrencyException`, so the request fails with **500** instead of 404. (A missing *planning* does return 404.) The same applies to finishing a job that is **already finished**: the business rule throws `BusinessRuleViolationException`, which the finish action does not map to 409 (unlike the plan action), so that is a 500 too. Bonus: the exception message reads "Maintenance job with id ... found." (missing "not").
- **.NET:** `src/WorkshopManagementAPI/Controllers/WorkshopPlanningController.cs` (`FinishMaintenanceJobAsync`), `src/WorkshopManagementAPI/Domain/Entities/WorkshopPlanning.cs` (`FinishMaintenanceJob`), `src/WorkshopManagementAPI/Domain/BusinessRules/MaintenanceJobRules.cs` (`FinishedMaintenanceJobCanNotBeFinished`).
- **Java status:** fixed in Java (2026-11-26). Phases 6a and 6c first ported it (message without "not", both exceptions unmapped → 500). Now `WorkshopPlanningController.finishMaintenanceJob` maps `MaintenanceJobNotFoundException` to **404** with an empty body (like the 404 for a missing planning) and `BusinessRuleViolationException` to **409** with `{ "errorMessage": ... }` (like the plan action). `WorkshopPlanning.finishMaintenanceJob` throws `MaintenanceJobNotFoundException("Maintenance job with id <uuid> not found.")`.
- **Behavior change:**
  - API: finishing an unknown job returns 404 (was 500 with Boot's JSON error body); finishing an already finished job returns 409 `{"errorMessage": "An already finished job can not be finished."}` (was 500). No error is logged for either any more (Boot logged the unhandled exception). The exception message now reads "... not found.".
  - WebApp: no visible change. Its finish action retries every exception from the API call and then shows the Offline view (Q60), so a 404 or 409 ends where the 500 did. (The finish page of an unknown job does not get this far anyway: it already ends in the Offline view on the `GET`, see Q61.)
  - Docs updated: [message catalog](../src/contracts/message-catalog.md) (finish row), [porting guide](porting-guide.md) (6a/6c).
  - Tests: `finishMaintenanceJob_UnknownJob_Returns404WithoutBody`, `finishMaintenanceJob_AlreadyFinished_Returns409WithErrorMessage` (`WorkshopPlanningControllerTest`) and `finish_Unknown_MaintenanceJob_Should_Throw_NotFound` (`DomainEdgeCaseTests`).
- **Fix (.NET):** Catch `MaintenanceJobNotFoundException` → `NotFound()` and `BusinessRuleViolationException` → `StatusCode(409, new BusinessRuleViolation(ex.Message))` in `FinishMaintenanceJobAsync`; add "not" to the message.

### Q3: TimeService fires 24h after start

- **Description:** The worker remembers the time it was created (`_lastCheck = DateTime.Now`) and checks every 10 seconds whether `(now - _lastCheck).Days > 0`. So the first `DayHasPassed` is published 24 hours after the service started, and then every 24 hours (plus up to 10 seconds of drift each time), not at midnight. A restart resets the clock. The day is measured with two local `DateTime.Now` values, so across a DST change it lasts 23 or 25 hours, and a manual clock change on the host shifts it (the containers run in UTC, so this does not occur in Compose).
- **.NET:** `src/TimeService/TimeWorker.cs`.
- **Java status:** ported (Phase 2). `TimeWorker` sets `lastCheck` in its constructor (after the publisher has connected, as in .NET), checks every `pitstop.time.check-interval` (10s) with `scheduleWithFixedDelay` (initial delay 0, like the loop), and publishes when `now - lastCheck >= pitstop.time.day-length` (1d) (= `TimeSpan.Days > 0`). `lastCheck` is set to the time of the publishing check, so the drift of up to one interval per day is reproduced (`TimeWorkerTest.checkDayHasPassed_ADayAfterThePreviousPublish_PublishesTheNextOne`). A restart resets the count, and the DST behavior follows from `LocalDateTime.now(clock)`, as in .NET. The dev profile keeps the faithful values (shorten per run with `--pitstop.time.day-length=1m` or `PITSTOP_TIME_DAYLENGTH`).
- **Fix:** Publish when the date changes (at midnight), and remember the last published day so a restart neither skips nor repeats a day. For elapsed time, use a monotonic clock rather than the wall clock.

### Q4: VehicleDTO.OwnerId never filled

- **Description:** `VehicleDTO` has an `OwnerId` property, and the domain `Vehicle` has an `OwnerId`, but the mapper `MapToDTO(this Vehicle source)` does not copy it. So the vehicles embedded in the planning and job responses (`GET /api/workshopplanning/{date}` and `.../jobs/{jobId}`) always have `ownerId: null`. The refdata endpoints (`/api/refdata/vehicles[/{licenseNumber}]`) are not affected: they return the repository model, where `OwnerId` is filled, and that is what the WebApp uses to look up the owner. Q4 concerns only this WorkshopManagementAPI mapping: the VehicleManagementAPI returns its `Vehicle` entity with `ownerId` filled (verified in Phase 4).
- **.NET:** `src/WorkshopManagementAPI/Mappers/Mappers.cs` (`MapToDTO(this Vehicle source)`), `src/WorkshopManagementAPI/DTOs/VehicleDTO.cs`.
- **Java status:** ported (Phase 6c): `VehicleDto.createFrom` sets `ownerId` to `null`, with a comment (covered by `WorkshopPlanningControllerTest`); the refdata vehicle has it. The WebApp (Phase 9) is not affected: it looks up the owner through the refdata vehicle (`GET /api/refdata/vehicles/{licenseNumber}`, `ownerId` filled); the `ownerId: null` of the planning's vehicles is read but never used. Covered by `RestClientsTest.workshop_GetPlanning_ReadsTheJobs_IgnoringTheApiStatusAndMissingOwnerId` and `WorkshopManagementControllerTest.registerMaintenanceJob_ValidForm_PlansTheJobForTheOwnerOfTheVehicleAndShowsTheDay`.
- **Fix:** Map `OwnerId`, or remove it from the DTO.

### Q5: Bootstrap 3 CDN with Bootstrap 4 fallback

- **Description:** The layout loads **Bootstrap 3.3.7** (CSS and JS) and jQuery 2.2.0 from the Microsoft CDN, with the local `wwwroot/lib` copies as `asp-fallback-*` fallback. The local copy is **Bootstrap 4.1.3**, so when the CDN is unreachable the app silently switches to an incompatible major version (the markup uses Bootstrap 3 classes like `navbar-inverse`).
- **.NET:** `src/WebApp/Views/Shared/_Layout.cshtml` (lines 8–10 and 44–55), `src/WebApp/wwwroot/lib/bootstrap/package.json` (version 4.1.3).
- **Java status:** ported (Phase 9; accepted 2026-11-26): the layout (`templates/shared/layout.html`) loads Bootstrap 3.3.7 and jQuery 2.2.0 from the Microsoft CDN. Thymeleaf has no `asp-fallback-*` tag helpers, so the fallback is the `<meta name="x-stylesheet-fallback-test">` + inline scripts that ASP.NET's tag helpers generate, copied verbatim from the rendered .NET HTML, with a comment. An unreachable CDN therefore still switches to the local Bootstrap 4.1.3 (and the local jQuery), as in .NET. The same goes for jquery.validate 1.14.0 / unobtrusive 3.2.6 in the non-dev profiles (dev uses the local unminified copies, as .NET Development). The `wwwroot/lib` copies are shipped byte-identical in `static/lib`. The alternatives were CDN only (no fallback) or local files only (the fix).
- **Fix:** Use one Bootstrap version, served locally (no CDN), and update the markup if that version is 4 or 5.

### Q6: RegisterPlanning command without an endpoint

- **Description:** A `RegisterPlanning` command class exists in the WorkshopManagementAPI and in the WebApp, but no controller action accepts it: plannings are created implicitly when the first job of a day is planned. The WebApp's copy is only used by the dead client method of Q11.
- **.NET:** `src/WorkshopManagementAPI/Commands/RegisterPlanning.cs`, `src/WebApp/Commands/RegisterPlanning.cs`.
- **Java status:** ported in the WorkshopManagementAPI (Phase 6a): the record `commands/RegisterPlanning` exists (`planningDate` as `LocalDateTime`), without an endpoint. Omitted in the WebApp (Phase 9), together with the Q11 client method, with a comment in `restclients/WorkshopManagementApi.java`.
- **Fix:** Remove the command, or add an explicit "register planning" endpoint if that is wanted functionally.

### Q7: Fragile InvoiceId

- **Description:** The invoice id is `$"{invoiceDate:yyyyMMddhhmmss}-{customerId.Substring(0, 4)}"`. `hh` is the **12-hour** clock without an AM/PM marker, so invoices created at 01:00:00 and 13:00:00 on the same day for customers that share the first four characters get the same id. Because `InvoiceId` is the primary key, the second insert fails (after the mail was sent, see Q27). `Substring(0, 4)` throws when a customer id is shorter than 4 characters (the WebApp generates 32-character ids, but the API accepts any string).
- **.NET:** `src/InvoiceService/InvoiceWorker.cs` (`HandleAsync(DayHasPassed)`, line 96); table definition in `src/InvoiceService/Repositories/SqlServerInvoiceRepository.cs`.
- **Java status:** fixed in Java (2026-11-26), with the smallest change (architect's choice from four options; the others were the full customer id, a random suffix, or a plain UUID). Phase 8 first ported it (`hh`, `substring(0, 4)`). Now `InvoiceWorker.createInvoiceId` builds `yyyyMMddHHmmss-<first (up to) 4 characters of the customer id>`: the 24-hour clock, and the whole customer id when it is shorter than 4 characters.
- **Behavior change:**
  - Afternoon invoices get the 24-hour time in their id: at 13:50:00 the id is `20261126135000-3f8a` (was `20261126015000-3f8a`, the .NET value). The id appears in the mail subject ("Pitstop Garage Invoice #..."), in the mail body ("Invoice reference") and as the `InvoiceId` primary key. The format and length are otherwise unchanged; existing rows are not touched.
  - A customer id shorter than 4 characters (e.g. `abc`) no longer aborts the `DayHasPassed` run: the invoice gets the id `...-abc` and is mailed and stored. (Was an exception, caught and acked, Q14: no customer was invoiced.)
  - **Remaining risk (accepted):** the id is still not collision-free. One `DayHasPassed` run invoices all customers in a loop, usually within the same second, so two customers whose ids share the first 4 characters get the same id, and the second insert fails after its mail was sent (Q27). With 32-hex-character ids from the WebApp the chance per pair is 1 in 65,536.
  - Golden files (`src/test/resources/golden/invoice-body-*.html`) regenerated: only the two "Invoice reference" lines changed. Since Q7 and Q28 share these files, they no longer equal the .NET output on those lines (and, since the Q28 fix, on the opening and closing lines either).
  - Tests (`InvoiceWorkerOutputTests`): `invoiceId_UsesTwentyFourHourClockAndFirst4CharactersOfCustomerId` (01:05:09 → `20261126010509-3f8a`, 13:05:09 → `20261126130509-3f8a`) and `dayHasPassed_CustomerIdShorterThan4Characters_UsesTheWholeCustomerIdInTheInvoiceId`; they replace the two `_Q7` tests.
- **Fix (.NET):** Use `HH`, and take `customerId.Substring(0, Math.Min(4, customerId.Length))`. For a collision-free id, use a sequence or UUID.

### Q8: Messages are published non-persistent

- **Description:** The publisher creates `BasicProperties` with only the `MessageType` header: no delivery mode (so **transient**, non-persistent) and no content type. The exchange and queues are durable, but messages that are still in a queue are lost when RabbitMQ restarts.
- **.NET:** `src/Infrastructure.Messaging/RabbitMQMessagePublisher.cs` (`PublishMessageAsync`).
- **Java status:** ported (non-persistent). Java does set `contentType=application/json`, see [ADR-0012](adr/0012-idiomatic-java-wire-format.md).
- **Fix:** Publish with delivery mode 2 (persistent), and consider publisher confirms.

### Q9: Transient registrations re-initialize per resolve

- **Description:** Several services are registered as **transient** with a factory that does expensive work in the constructor:
  - WorkshopManagementAPI: `SqlServerWorkshopPlanningEventSourceRepository` creates/checks its database and tables (with a 10 × 10 s retry) in the constructor; it is resolved for every request of `WorkshopPlanningController`, so the DB initialization runs **on every request**. The refdata repositories are transient too (cheap).
  - All publishers (CustomerManagementAPI, VehicleManagementAPI, WorkshopManagementAPI, TimeService): `IMessagePublisher` is transient, and the constructor connects to RabbitMQ. Controllers are created per request, so the APIs open (and, at the end of the request, dispose) **a new RabbitMQ connection per HTTP request** — including GET requests that never publish.
  - WorkshopManagementEventHandler: the `DbContext` is transient and runs `DBInitializer.Initialize` (EF migrations) on each resolve, but it is resolved only once (by the singleton hosted service), so in practice it is a long-lived context (see Q22).
  - Notification/Invoice: repositories are transient, but resolved once by the singleton worker.
- **.NET:** `src/WorkshopManagementAPI/Program.cs`, `src/Infrastructure.Messaging/Configuration/Configuration.cs` (`AddTransient<IMessagePublisher>`/`AddTransient<IMessageHandler>`), `src/WorkshopManagementEventHandler/Program.cs`, `src/NotificationService/Program.cs`, `src/InvoiceService/Program.cs`.
- **Java status:** fixed by platform: Spring beans are singletons, so DB initialization runs once at startup and each service keeps one RabbitMQ connection. Verified per service: CustomerManagementAPI (one publisher connection at startup), WorkshopManagementEventHandler (database created and migrated once by the `FlywayMigrationStrategy`), NotificationService and InvoiceService (repository bean initializes the database once; if that finally fails, the bean creation fails and the app exits, as the .NET host does), WorkshopManagementAPI (Phase 6b: the event-store repository, the refdata repository and the command handlers are singletons; "Initialize Database" is logged once, at startup).
- **Fix (.NET):** Register publishers and repositories as singletons and move DB initialization to startup.

### Q10: Vehicle API Swagger UI label says "CustomerManagement"

- **Description:** The VehicleManagementAPI registers its OpenAPI document with the correct title **"VehicleManagement API"** (`SwaggerDoc`), but the Swagger UI endpoint is registered as `SwaggerEndpoint("/swagger/v1/swagger.json", "CustomerManagement API - v1")` (copy-paste from the CustomerManagementAPI). So only the **definition label in the Swagger UI** is wrong, not the document title. *(The porting plan describes this as "the Swagger title says CustomerManagement"; that is not accurate.)*
- **.NET:** `src/VehicleManagementAPI/Program.cs` (lines 25 and 52).
- **Java status:** fixed in Java (2026-11-26). Phase 4 first ported it: `springdoc.swagger-ui.urls[0].name` (the counterpart of `SwaggerEndpoint(url, name)`) was "CustomerManagement API - v1". Now the label in the VehicleManagementAPI's `application.yml` is "VehicleManagement API - v1"; the OpenAPI title stays "VehicleManagement API" (`OpenApiConfiguration`).
- **Behavior change:** the Swagger UI's definition dropdown shows "VehicleManagement API - v1", and `/swagger/v1/swagger.json/swagger-config` returns `urls[0].name = "VehicleManagement API - v1"`. The document URL, the document itself and the API are unchanged. Docs updated: [porting guide](porting-guide.md) (R9 example, R13 tip) and `src/README.md`. Test: `OpenApiConfigurationTest` (title, version and UI label).
- **Fix (.NET):** Label the Swagger UI endpoint "VehicleManagement API - v1" in `src/VehicleManagementAPI/Program.cs`.

### Q11: WebApp client declares a nonexistent endpoint

- **Description:** The Refit interface `IWorkshopManagementAPI` declares `[Post("/workshopplanning/{planningDate}")] RegisterPlanning(...)`, and the wrapper class exposes it, but the WorkshopManagementAPI has no such endpoint, and no WebApp controller calls the method.
- **.NET:** `src/WebApp/RESTClients/IWorkshopManagementAPI.cs` (line 11), `src/WebApp/RESTClients/WorkshopManagementAPI.cs` (line 57).
- **Java status:** omitted, with a comment in `restclients/WorkshopManagementApi.java` (Phase 9, verified).
- **Fix:** Nothing left to fix in Java; remove the method in .NET.

### Q12: RabbitMQ connect retry never retries

- **Description:** Publisher and handler connect inside `Policy.Handle<Exception>().WaitAndRetry(9, 5s).Execute(async () => { ... })`. A **synchronous** Polly policy is given an **async** lambda; the compiler binds it to `Execute<Task>(Func<Task>)`. The policy only sees the returned `Task`, never the exception inside it, so:
  - there is exactly **one** attempt and **no retry** (and no "Retrying in 5 sec." log);
  - a connection failure ends up as an **unobserved task exception**: no crash, no error log;
  - the constructor/`Start` returns **before** the connection exists, so a publish can race with the connect (null channel), and a handler that failed to connect simply never consumes.
  This was verified with a minimal program against Polly 8.8.0 (one attempt, exception unobserved, compiler warning CS4014).
- **.NET:** `src/Infrastructure.Messaging/RabbitMQMessagePublisher.cs` (`Connect`), `src/Infrastructure.Messaging/RabbitMQMessageHandler.cs` (`Start`). The same pattern (sync policy around an async call) is in Q21.
- **Java status:** fixed in Java: the blocking `Retry.run(9, 5s, ...)` helper really retries (1 attempt + up to 9 retries) and logs each failure; after the last retry the exception propagates, so the service does not silently run without a connection.
- **Fix (.NET):** Use an async policy (`WaitAndRetryAsync(...).ExecuteAsync(...)`) and await it.

### Q13: Unacknowledged messages on false or exception

- **Description:** The handler acks a message only when the callback returns `true`; on `false` it does nothing: **no ack and no nack**. The message stays "unacked" on the channel until the connection closes and is then redelivered. The same happens when the callback **throws** (there is no catch around it), e.g. when the EventHandler gets invalid JSON (it deserializes outside its `try`) or the AuditlogService cannot write its file. Note that no current worker returns `false`: they all return `true`, even on errors (see Q14).
- **.NET:** `src/Infrastructure.Messaging/RabbitMQMessageHandler.cs` (`Consumer_Received`, `HandleEvent`); `src/WorkshopManagementEventHandler/EventHandlerWorker.cs` (line 38).
- **Java status:** ported: no ack and no nack on `false`. The Java handler adds a catch-all around the callback (logs the error); the message then stays unacked as in .NET. Verified per worker: the AuditlogService lets a file `IOException` propagate (Phase 1); the EventHandler parses the body before its `try` as in .NET, so a body that is not JSON is not acked (Phase 5, unit test `invalidJson_Throws_SoTheMessageIsNotAcked`).
- **Fix:** `basicNack` (with or without requeue) on `false`/exception, ideally with a dead-letter queue.

### Q14: Workers ack every failed message

- **Description:** The WorkshopManagementEventHandler catches every exception in its callback, logs it, and returns `true` ("always acknowledge message - any errors need to be dealt with locally"), so a message that failed for any reason (e.g. a `MaintenanceJobFinished` for an unknown job → `NullReferenceException`) is **acked and lost**. Duplicate keys (`DbUpdateException`) are caught per handler, logged as "Skipped adding ...", and acked. *(The plan names only the EventHandler; the NotificationService and InvoiceService behave the same: catch-all, log, return `true`.)*
- **.NET:** `src/WorkshopManagementEventHandler/EventHandlerWorker.cs` (`HandleMessageAsync`), `src/NotificationService/NotificationWorker.cs`, `src/InvoiceService/InvoiceWorker.cs`.
- **Java status:** ported. EventHandler (Phase 5, unit-tested): duplicate keys (`DataIntegrityViolationException`) are logged and skipped; other errors, a body that does not match its type and a `MaintenanceJobFinished` for an unknown job are logged and acked. NotificationService (Phase 7): it has no special duplicate handling, so a duplicate `CustomerRegistered` goes to the catch-all ("Error while handling CustomerRegistered event.") and is acked; seen live. InvoiceService (Phase 8): the same as the NotificationService; the body is parsed inside the `try`, so invalid JSON is logged and acked (unit-tested).
- **Fix:** Distinguish expected (duplicate → ack) from unexpected failures (→ nack to a dead-letter queue, or retry).

### Q15: Save and publish without outbox

- **Description:** The WorkshopManagementAPI command handlers save the new events in the event store (in a transaction) and then publish them to RabbitMQ in a loop. The CustomerManagementAPI and VehicleManagementAPI controllers do the same with their entity: `SaveChangesAsync()`, then `PublishMessageAsync()`. If the process dies or the publish fails after the save, the change is stored but no event is published (and the client gets a 500 even though the change was made): a classic **dual write**.
- **.NET:** `src/WorkshopManagementAPI/CommandHandlers/PlanMaintenanceJobCommandHandler.cs`, `src/WorkshopManagementAPI/CommandHandlers/FinishMaintenanceJobCommandHandler.cs`, `src/WorkshopManagementAPI/Repositories/SqlServerWorkshopPlanningEventSourceRepository.cs` (`SaveAsync`); `src/CustomerManagementAPI/Controllers/CustomersController.cs` and `src/VehicleManagementAPI/Controllers/VehiclesController.cs` (`RegisterAsync`).
- **Java status:** ported, with a comment at each save-then-publish: `CustomersController.register` (Phase 3), `VehiclesController.register` (Phase 4), and both command handlers of the WorkshopManagementAPI (Phase 6b).
- **Fix:** Transactional outbox (store events and outbox rows in one transaction, publish from the outbox), or publish from the event store with a "published up to version" marker.

### Q16: .NET runtime images lack curl

- **Description:** The API and WebApp Dockerfiles define `HEALTHCHECK ... CMD curl --silent --fail http://localhost:<port>/hc`, but the runtime images (`mcr.microsoft.com/dotnet/aspnet:10.0`, Ubuntu 24.04) contain neither `curl` nor `wget`, so the health check always fails and the containers are reported as **unhealthy**. Verified by running `command -v curl` in `pitstop-dotnet-aspnet-base:1.0`. There is no functional impact, because nothing in the .NET compose file depends on container health.
- **.NET:** `src/dotnet-aspnet-base-dockerfile`, `src/CustomerManagementAPI/Dockerfile`, `src/VehicleManagementAPI/Dockerfile`, `src/WorkshopManagementAPI/Dockerfile`, `src/WebApp/Dockerfile` (the WebApp installs `curl` only in its build stage).
- **Java status:** fixed in Java: `pitstop-java-runtime-base` installs `curl`.
- **Fix (.NET):** Install `curl` in the runtime base image, or use a health-check binary that ships with the app.

### Q17: RabbitMQ automatic recovery

- **Description:** The .NET publisher sets `AutomaticRecoveryEnabled = true` explicitly; the handler does not set it. *(The porting plan says recovery is "off in the .NET handler"; that is not accurate.)* RabbitMQ.Client has defaulted it to `true` since 6.x, and the version used (7.2.2, pinned in `src/Infrastructure.Messaging/Infrastructure.Messaging.csproj`, not in `Directory.Packages.props`) documents "Defaults to true", so automatic connection recovery is **on in both**. The Java `amqp-client` also enables it by default. So there is no functional difference expected; what remains is that the two client libraries implement recovery (topology and consumer recovery, intervals) differently.
- **.NET:** `src/Infrastructure.Messaging/RabbitMQMessagePublisher.cs` (line 95), `src/Infrastructure.Messaging/RabbitMQMessageHandler.cs` (`Start`, no setting).
- **Java status:** platform difference (minor): recovery on by default in both; no action needed.
- **Fix:** Set the recovery options explicitly in both publisher and handler, so the behavior does not depend on library defaults.

### Q18: Route case sensitivity

- **Description:** The API controllers use `[Route("/api/[controller]")]`, which produces PascalCase routes (`/api/Customers`, `/api/Vehicles`, `/api/WorkshopPlanning`, `/api/RefData`). The WebApp's Refit clients call lowercase URLs (`/api/customers`, `/api/workshopplanning/...`, `/api/refdata/...`). This works only because ASP.NET Core matches routes **case-insensitively**. Spring MVC matching is **case-sensitive**.
- **.NET:** `src/CustomerManagementAPI/Controllers/CustomersController.cs`, `src/VehicleManagementAPI/Controllers/VehiclesController.cs`, `src/WorkshopManagementAPI/Controllers/WorkshopPlanningController.cs`, `src/WorkshopManagementAPI/Controllers/RefDataController.cs`; clients in `src/WebApp/RESTClients/I*.cs`.
- **Java status:** platform difference: Java maps the lowercase routes only. PascalCase URLs (e.g. typed by hand from the .NET Swagger UI) return 404 in Java. The `Location` header of a 201 is lowercase too (`/api/customers/{id}`, `/api/vehicles/{licenseNumber}`; .NET: `/api/Customers/{id}`, `/api/Vehicles/{licenseNumber}`, from the route template).
  - **WebApp (Phase 9):** the same applies to the WebApp's own pages. .NET's conventional route `{controller=Home}/{action=Index}/{id?}` is case-insensitive and generates PascalCase links (`/CustomerManagement/Details/3f8a...`, `/WorkshopManagement?planningDate=...`); Java maps and generates lowercase paths (`/customermanagement/details/3f8a...`), so a PascalCase URL typed by hand (or a bookmark from the .NET version) is a 404. Query-string and form-field names are case-sensitive in Java too (`?planningdate=` is ignored, so the page shows today). The UI test only clicks, so it is not affected. Also matching the WebApp's paths case-insensitively (`PathPatternParser.setCaseSensitive(false)` in a `WebMvcConfigurer`, about 5 lines; the links stay lowercase) was declined in the Step 4 review (2026-11-26): lowercase only.
- **Fix:** Not needed. Optionally make Spring's path matching case-insensitive if exact parity is ever required.

### Q19: Single-host handler constructors drop the host

- **Description:** Two of the six `RabbitMQMessageHandler` constructors take a single `host` but pass an **empty host list** (`[]`) to the main constructor, so the host is silently dropped and connecting cannot work. Nothing uses them: the DI registration uses the constructor with host, virtual host and port, which passes `[host]` correctly.
- **.NET:** `src/Infrastructure.Messaging/RabbitMQMessageHandler.cs` (lines 22–34); used constructor in `src/Infrastructure.Messaging/Configuration/Configuration.cs`.
- **Java status:** not ported (the Java handler is created from a `RabbitMqSettings` record).
- **Fix (.NET):** Pass `[host]`, or remove the unused constructors.

### Q20: TimeService computes passedDay but never uses it

- **Description:** `DateTime passedDay = _lastCheck.AddDays(-1);` is computed and never used; `DayHasPassed` carries no date.
- **.NET:** `src/TimeService/TimeWorker.cs` (line 37).
- **Java status:** not ported (Phase 2): `passedDay` is not computed; a comment in `TimeWorker.checkDayHasPassed` and in the `DayHasPassed` Javadoc points to Q20.
- **Fix:** Remove it, or add the day to the `DayHasPassed` event (a contract change for all consumers).

---

## Additional findings (found during verification)

### Q21: Mail failures are swallowed and logged as sent

- **Description:** Both mail classes send with `await Policy...WaitAndRetry(3, 2s).Execute(() => client.SendMailAsync(m)).ContinueWith(_ => Log.Information("... sent ..."))`. Like Q12, the synchronous policy never sees an asynchronous SMTP failure, so it **never retries**. Worse, `ContinueWith` runs whether the send succeeded or failed, and awaiting the continuation does not rethrow the send's exception: a failed send is **logged as sent and swallowed**. Consequences: the NotificationService deletes the jobs it "notified" about, and the InvoiceService stores the invoice and marks the jobs as invoiced, even though no mail went out.
- **.NET:** `src/NotificationService/NotificationChannels/SMTPEmailNotifier.cs` (lines 32–36), `src/InvoiceService/CommunicationChannels/SMTPEmailCommunicator.cs` (lines 26–30); callers in `NotificationWorker.cs` and `InvoiceWorker.cs` (`HandleAsync(DayHasPassed)`).
- **Java status:** ported (decided 2026-11-26): catch the send exception, still log the "sent" message, and continue (with a `// Faithful port: quirk Q21` comment). NotificationService (Phase 7): done; the jobs are deleted after a failed send, as in .NET. InvoiceService (Phase 8): done; the invoice is stored and the jobs are marked as invoiced after a failed send, no error is logged, and "Invoice mail sent to printing company." is logged anyway (unit test `sendEmail_SmtpServerUnreachable_SwallowsTheError_Q21`). Only the actual send is inside the swallowing `try`; building the MIME message (including reading the banner) happens outside it, so a missing banner file still fails visibly, as in .NET.
- **Fix:** Retry the send properly, let a final failure propagate, and only delete/mark the jobs after a successful send.

### Q22: EventHandler DbContext is poisoned by a failed save

- **Description:** The EventHandler's `DbContext` is injected once into the singleton hosted service and lives as long as the process (see Q9). When `SaveChangesAsync` fails (e.g. a duplicate key from a redelivered `CustomerRegistered`), EF Core keeps the failed entity in the change tracker in the `Added` state. Every later `SaveChangesAsync` tries to insert it again and fails too, so **every subsequent message is "skipped"** until the service restarts. (This follows from EF Core's documented change-tracker behavior; it was not reproduced in a running system.)
- **.NET:** `src/WorkshopManagementEventHandler/EventHandlerWorker.cs`, `src/WorkshopManagementEventHandler/Program.cs`.
- **Java status:** platform difference: Spring Data JPA runs each repository call (or each message) in its own transaction/persistence context, so a failed insert does not affect later messages. Not reproduced. The EventHandler (Phase 5) runs each message in one `TransactionTemplate` transaction (the counterpart of one `SaveChangesAsync`).
- **Fix (.NET):** Create a `DbContext` per message (scope or `IDbContextFactory`), or clear the change tracker after a failure.

### Q23: Finish endpoint ignores the route jobId

- **Description:** `PUT /api/workshopplanning/{planningDate}/jobs/{jobId}/finish` binds `jobId` from the route but never uses it: the job to finish is taken from `command.JobId` in the body. A request whose route and body disagree finishes the job from the body.
- **.NET:** `src/WorkshopManagementAPI/Controllers/WorkshopPlanningController.cs` (`FinishMaintenanceJobAsync`), `src/WorkshopManagementAPI/CommandHandlers/FinishMaintenanceJobCommandHandler.cs`.
- **Java status:** ported (Phase 6c): the route `jobId` is bound and must be a GUID (400 otherwise, as in .NET), but the handler gets the body's command. Unit test `finishMaintenanceJob_RouteJobIdDiffersFromBody_FinishesTheJobOfTheBody`; the `FinishMaintenanceJob` Javadoc (Phase 6a) points it out.
- **Fix:** Use the route id, and return 400 when the body contains a different one.

### Q24: TimeService ignores stop

- **Description:** `StopAsync` cancels a token that the worker loop never checks: the loop is an `async void` method with `while (true)` and `Thread.Sleep(10000)`. The loop only ends because the process exits.
- **.NET:** `src/TimeService/TimeWorker.cs`.
- **Java status:** platform difference (Phase 2): `TimeWorker` implements `SmartLifecycle`; `stop()` shuts down its single-thread `ScheduledExecutorService` (no further check once `stop()` returns; a running check may finish, max 5 s). Covered by `TimeWorkerTest.stop_AfterStart_EndsTheChecks` and `start_AfterStop_ResumesTheChecksWithoutResettingTheDay`.
- **Fix (.NET):** Use a `BackgroundService` with `await Task.Delay(interval, stoppingToken)`.

### Q25: Messaging configuration uses shared static fields

- **Description:** `UseRabbitMQMessageHandler` and `UseRabbitMQMessagePublisher` store the parsed settings in **static** fields of one class, and the DI factory lambdas read those fields at resolve time. A service that registers both a handler and a publisher would create both from the settings of the last call. No service does that today, so the bug is latent. A related detail: the validation error message is built without a line break after "Invalid RabbitMQ configuration:".
- **.NET:** `src/Infrastructure.Messaging/Configuration/Configuration.cs`.
- **Java status:** not ported: each bean is created from its own `RabbitMqSettings` record.
- **Fix (.NET):** Capture the settings in a local variable per registration.

### Q26: Invoice amount column overflows at 1000

- **Description:** The `Invoice.Amount` column is `decimal(5,2)`, so the maximum is 999.99. An invoice for more than about 54 hours of work (at € 18.50/hour) cannot be stored: the insert fails with an arithmetic overflow, after the mail was sent (see Q27), and the jobs are invoiced again on the next `DayHasPassed`.
- **.NET:** `src/InvoiceService/Repositories/SqlServerInvoiceRepository.cs` (`InitializeDBAsync`).
- **Java status:** ported (Phase 8, same DDL). Verified that SQL Server rejects 1000.00 for `decimal(5,2)` with error 8115 ("Arithmetic overflow error converting numeric to data type numeric").
- **Fix:** Use a wider column, e.g. `decimal(10,2)`.

### Q27: Invoice is mailed before it is stored, without a transaction

- **Description:** Per customer, the InvoiceService first sends the invoice mail and then stores it. Storing is two statements without a transaction: insert the invoice, then set `InvoiceSent = 1` on the jobs. If the insert fails (Q7 collision, Q26 overflow), the mail has gone out but the jobs stay un-invoiced and are invoiced again the next day; the exception also aborts the loop, so the remaining customers are skipped until the next `DayHasPassed`.
- **.NET:** `src/InvoiceService/InvoiceWorker.cs` (`HandleAsync(DayHasPassed)`), `src/InvoiceService/Repositories/SqlServerInvoiceRepository.cs` (`RegisterInvoiceAsync`).
- **Java status:** ported (Phase 8, same order, no transaction). Unit test `dayHasPassed_MailIsSentBeforeTheInvoiceIsStored_AndAStoreFailureSkipsLaterCustomers_Q27`: the mail goes out first, then the store fails, and the next customer gets nothing.
- **Fix:** Store the invoice and mark the jobs in one transaction, then send the mail (or use an outbox for the mail).

### Q28: Malformed invoice HTML

- **Description:** The invoice mail body starts with `<htm><body ...>`, uses `<image src='cid:banner.jpg'>` instead of `<img>`, and ends with `</htm></body>` (wrong tag name and wrong nesting order). Mail clients render it anyway.
- **.NET:** `src/InvoiceService/InvoiceWorker.cs` (`SendInvoice`).
- **Java status:** fixed in Java (2026-11-26), tags only (architect's choice; the alternatives were a full HTML5 document with doctype and `<head>`, a template file with hand-written encoding, or a Thymeleaf template, the last two also fixing Q53). Phase 8 first ported it, **verified byte-for-byte** against the real .NET worker with golden files (including null address lines, a non-ASCII name and HTML in a description; see [conventions: golden files](conventions.md#14-golden-files-for-byte-exact-output)) and live in MailDev. Now `InvoiceWorker.sendInvoice` opens the body with `<html><body ...>`, shows the banner with `<img src='cid:banner.jpg' alt='Pitstop Garage'>`, and closes with `</body></html>`. Everything else is still the same StringBuilder code.
- **Behavior change:**
  - The mail body differs from the .NET body on three lines: the first (`<html>` instead of `<htm>`), the second (`<img ... alt='Pitstop Garage'>` instead of `<image ...>`; the `alt` text shows when a mail client blocks images) and the last (`</body></html>`). The rest of the body, the subject, the banner attachment (`cid:banner.jpg`) and the MIME structure are unchanged. No visible change expected: mail clients rendered the old markup too. (The invoice id lines already differ since the Q7 fix.)
  - Still no doctype or `<head>`. (Values are HTML-encoded since the Q53 fix.)
  - Golden files (`src/test/resources/golden/invoice-body-*.html`) regenerated: only those three lines changed. Test: `dayHasPassed_RendersTheGoldenMailBodies` (`InvoiceWorkerOutputTests`; was `..._Q28`). The sample bodies in `SmtpEmailCommunicatorTests` use valid HTML now too (they are opaque input for the communicator).
- **Fix (.NET):** In `SendInvoice`, write `<html>`, `<img src='cid:banner.jpg' alt='Pitstop Garage'>` and `</body></html>`.

---

## Findings while porting (Phase 1 and later)

### Q29: AuditlogService reads the clock twice per message

- **Found in:** Phase 1.
- **Description:** `HandleMessageAsync` calls `DateTime.Now` twice: once for the timestamp in the line and once for the file name. A message handled exactly at midnight can get yesterday's timestamp in today's file (or, in theory, the other way around). Harmless in practice, but the audit log is then not strictly ordered per file.
- **.NET:** `src/AuditlogService/AuditLogWorker.cs` (`HandleMessageAsync`).
- **Java status:** fixed in Java (2026-11-26). Phase 1 first ported it (two clock reads). Now `AuditLogWorker.handleMessage` reads the (injected) clock once and uses that value for both the line's timestamp and the file name.
- **Behavior change:** a message handled exactly at midnight now lands in the file of the day in its timestamp, so every line in a file carries that file's date. The line format, file name format and the clock's time zone are unchanged. Test: `handleMessage_ClockPassesMidnightDuringHandling_WritesTimestampToFileOfTheSameDay` (`AuditLogWorkerTest`; it replaces `handleMessage_ClockPassesMidnightBetweenReads_WritesYesterdaysTimestampToTodaysFile`).
- **Fix (.NET):** Read the clock once per message (`var now = DateTime.Now;`) and use that value for both.

### Q30: JSON property names are matched case-sensitively

- **Found in:** Phase 3.
- **Description:** Newtonsoft (the .NET input formatter) binds JSON properties case-insensitively, so `{"CustomerId": ...}` and `{"customerId": ...}` both work in .NET. Jackson is case-sensitive: a PascalCase property is ignored (unknown properties are ignored), so the field stays `null`. Verified: `POST /api/customers {"CustomerId":"x","Name":"y"}` gives 500 in Java (the key is `null`) and 201 in .NET. The Java WebApp and the message catalog use camelCase, so there is no functional impact.
- **.NET:** `AddNewtonsoftJson()` in `src/CustomerManagementAPI/Program.cs`, `src/VehicleManagementAPI/Program.cs` and `src/WorkshopManagementAPI/Program.cs`; the workers' `ToObject<T>()` is case-insensitive too.
- **Java status:** platform difference, no code change (accepted 2026-11-26). Applies to the VehicleManagementAPI too (Phase 4): `{"LicenseNumber":"AB-123-C"}` gives 201 in .NET and 500 in Java (`licenseNumber` stays `null`; see the R7 status table in the porting guide).
- **Fix (if exact parity is ever needed):** `spring.jackson.mapper.accept-case-insensitive-properties: true` (and the same feature on the `MessageSerializer` mapper for messages).

### Q31: "Skipped adding vehicle" goes to the console only

- **Found in:** Phase 5.
- **Description:** The EventHandler's `VehicleRegistered` handler reports a duplicate with `Console.WriteLine("Skipped adding vehicle ...")`, while the other handlers use `Log.Warning`. So this message never reaches Seq.
- **.NET:** `src/WorkshopManagementEventHandler/EventHandlerWorker.cs` (`HandleAsync(VehicleRegistered)`, line 85).
- **Java status:** fixed in Java: the conventions forbid `System.out`, so Java logs it with `log.warn` (and it does reach Seq).
- **Fix (.NET):** `Log.Warning`, like the other handlers.

### Q32: MaintenanceJobFinished handler logs "Skipped adding"

- **Found in:** Phase 5.
- **Description:** The EventHandler's `MaintenanceJobFinished` handler catches `DbUpdateException` and logs "Skipped adding maintenance job with id ...", although it updates an existing job (copy/paste of the `MaintenanceJobPlanned` handler). Cosmetic.
- **.NET:** `src/WorkshopManagementEventHandler/EventHandlerWorker.cs` (`HandleAsync(MaintenanceJobFinished)`, line 183).
- **Java status:** ported (same text).
- **Fix:** "Skipped updating maintenance job ...".

### Q33: EventHandler logs as WorkshopManagementEventhandler

- **Found in:** Phase 5.
- **Description:** The Serilog `Application` property of the EventHandler is `WorkshopManagementEventhandler` (lowercase "h"), unlike its project and assembly name `WorkshopManagementEventHandler`. All other services use their project name.
- **.NET:** `src/WorkshopManagementEventHandler/appsettings.Development.json`, `appsettings.Production.json` (`Serilog:Properties:Application`).
- **Java status:** fixed in Java (2026-11-26). Phase 5 first ported it (`spring.application.name: WorkshopManagementEventhandler`, so `service.name` in Seq was identical to the .NET `Application`). Now `spring.application.name` in the EventHandler's `application.yml` is `WorkshopManagementEventHandler`, the project name, like all other services.
- **Behavior change:** the EventHandler's logs arrive in Seq with `service.name = WorkshopManagementEventHandler`. Seq's property comparisons with `=` are case-sensitive, so a saved query or signal on `service.name = 'WorkshopManagementEventhandler'` no longer matches; update it (or use `ci` for a case-insensitive match). The Java and .NET EventHandlers now log under different names. Docs updated: [conventions](conventions.md) (§5), [ADR 0008](adr/0008-seq-for-centralized-logging.md) and `src/README.md`. Test: `ApplicationConfigurationTest`.
- **Fix (.NET):** Set `Serilog:Properties:Application` to `WorkshopManagementEventHandler` in `src/WorkshopManagementEventHandler/appsettings.Development.json` and `appsettings.Production.json` (and update saved Seq queries).

### Q34: AggregateRoot.IsReplaying is dead code

- **Found in:** Phase 6a.
- **Description:** `AggregateRoot` sets a private `IsReplaying` property to `true` before replaying the history and back to `false` afterwards, but nothing ever reads it.
- **.NET:** `src/WorkshopManagementAPI/Domain/Core/AggregateRoot.cs` (lines 18, 49, 56).
- **Java status:** not ported.
- **Fix (.NET):** Remove it.

### Q35: Parallel-jobs rule fires at 3 but says "more than 3"

- **Found in:** Phase 6a.
- **Description:** `NumberOfParallelMaintenanceJobsMustNotExceedAvailableWorkStations` rejects a job when it overlaps with `>= 3` planned jobs (so at most 3 jobs run in parallel, which is right for 3 workstations), but the message says "Maintenancejob overlaps with more than 3 other jobs."
- **.NET:** `src/WorkshopManagementAPI/Domain/BusinessRules/WorkshopPlanningRules.cs`.
- **Java status:** ported (rule and message verbatim; the WebApp shows the message to the user on a 409).
- **Fix:** "... overlaps with 3 or more other jobs." (or "... would exceed the 3 available workstations.").

### Q36: License-number regex follows .NET semantics

- **Found in:** Phase 6a.
- **Description:** The license-number pattern `^((\d{1,3}|[a-z]{1,3})-){2}(\d{1,3}|[a-z]{1,3})$` is checked with .NET's `Regex.IsMatch(..., RegexOptions.IgnoreCase)`. In .NET, `\d` matches any Unicode decimal digit (e.g. Arabic-Indic `١٢-AB-34` is valid), and `$` also matches before a final `\n` (`"AB-12-CD\n"` is valid). Java's defaults differ (ASCII `\d`; `$` also before `\r` and other line terminators).
- **.NET:** `src/WorkshopManagementAPI/Domain/ValueObjects/LicenseNumber.cs` (line 11), `src/VehicleManagementAPI/Controllers/VehiclesController.cs` (line 42).
- **Java status:** ported: `Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS | Pattern.UNIX_LINES` in `LicenseNumber` (Phase 6a) and `VehiclesController` (Phase 4), both unit-tested. `LicenseNumberPatternTest` (Phase 4) compares 25 inputs with results produced by .NET itself: 22 match, including `"AB-12-CD\n"` (valid), `"AB-12-CD\r"`, `"\r\n"`, U+0085 and U+2028 (invalid), and Arabic-Indic digits (valid); the 3 exceptions are Q43.
- **Fix:** Restrict to ASCII digits and an exact end of input (`\z`) in both places.

### Q37: One-job-per-vehicle rule is case-sensitive

- **Found in:** Phase 6a.
- **Description:** `NumberOfParallelMaintenanceJobsOnAVehicleMustNotExceedOne` compares `j.Vehicle.Id == command.VehicleInfo.LicenseNumber`, i.e. the license numbers as case-sensitive strings (through the implicit `LicenseNumber` → `string` conversion). So `ab-12-cd` and `AB-12-CD` count as two vehicles, while the license-number format itself is case-insensitive.
- **.NET:** `src/WorkshopManagementAPI/Domain/BusinessRules/WorkshopPlanningRules.cs`.
- **Java status:** ported (unit-tested in `JavaPortDomainTests`).
- **Fix:** Normalize license numbers (e.g. to upper case) in `LicenseNumber`, or compare case-insensitively.

### Q38: Plan-job Location header contains a type name

- **Found in:** Phase 6a; verified in Phase 6c.
- **Description:** `CreatedAtRoute("GetByDate", new { planningDate = planning.Id }, ...)` passes the `WorkshopPlanningId` object as the route value. It has implicit conversions to `string` and `DateTime`, but no `ToString()` override, and ASP.NET Core formats route values with `Convert.ToString` (which ignores implicit operators). So the `Location` header of a planned job is `http://<host>:5200/api/WorkshopPlanning/Pitstop.WorkshopManagementAPI.Domain.ValueObjects.WorkshopPlanningId`, not the planning's URL. Verified with a throwaway ASP.NET Core 10 app with the same routing setup (`UseMvc` legacy routing, `[Route("{planningDate}", Name = "GetByDate")]`). No client uses the header (the WebApp ignores it).
- **.NET:** `src/WorkshopManagementAPI/Controllers/WorkshopPlanningController.cs` (`PlanMaintenanceJobAsync`).
- **Java status:** ported (accepted 2026-11-26): `Location: http://<host>:5200/api/workshopplanning/nl.pitstop.workshopmanagementapi.domain.valueobjects.WorkshopPlanningId`, built from `planning.getId().getClass().getName()`: the Java type name, the counterpart of .NET's default `ToString()`, with the lowercase path of Q18. The alternatives were the literal .NET type name (byte-identical, but a hard-coded fake) or the date (a fix). Documented in `contracts/message-catalog.md`. No effect on the WebApp (Phase 9): its plan call ignores the 201's body and `Location` (Refit `Task`, Java `void`).
- **Fix:** Pass the date string (`new { planningDate = planning.Id.Value }`), or override `ToString()` in `WorkshopPlanningId`.

### Q39: Missing nested objects in a command body

- **Found in:** Phase 6a.
- **Description:** The .NET tuples (`CustomerInfo`/`VehicleInfo`), `Guid` and `DateTime` are structs: a missing JSON property becomes a default (`(null, null, null)`, `Guid.Empty`, `DateTime.MinValue`). In Java they are references and stay `null`. Example: a `PlanMaintenanceJob` without `customerInfo` is planned in .NET with an all-null customer, but is a `NullPointerException` (500) in Java. The WebApp always sends complete bodies, so this does not show in practice. Verified examples:
  - `POST /api/workshopplanning/{date}/jobs` with the body `{}`: .NET 201 (a job with `Guid.Empty`, `DateTime.MinValue` and an all-null customer/vehicle), Java 500 (Phase 6c).
  - An explicit `"messageId": null` in a command body: .NET 400 (Newtonsoft cannot put `null` into a `Guid`, so `ModelState` is invalid), Java 201 (`UUID` accepts `null`; the id is never used). A *missing* `messageId` gives 201 in both. Applies to every command with a `Guid`/`DateTime` field (Phase 4).
  - A `MaintenanceJobPlanned` message without `customerInfo`/`vehicleInfo` in the InvoiceService: Java throws an NPE in the log statement, .NET fails on the `NOT NULL` insert; both end in the catch-all (logged, acked, nothing stored) (Phase 8).
  - WebApp forms (Phase 9; accepted 2026-11-26): a hidden `Date`/`Id` field that is **posted empty** is a binding error in both stacks, but when the form is re-rendered, .NET still has the struct default and Java has `null`, so the Cancel link is `?planningDate=&jobId=` in Java and `?planningDate=0001-01-01&jobId=00000000-...` in .NET. Only reachable with a hand-crafted POST; a field that is not posted at all keeps its default in both (the Java form models initialize it, see the [porting guide, WB3](porting-guide.md#wb3-forms-names-ids-values-and-messages-like-the-tag-helpers)).
- **.NET:** `src/WorkshopManagementAPI/Commands/PlanMaintenanceJob.cs`, `src/WorkshopManagementAPI/Events/MaintenanceJobPlanned.cs` (and every command with struct fields).
- **Java status:** platform difference, not emulated (accepted 2026-11-26).
- **Fix:** Validate command bodies in both versions (400 for missing required parts). For the `messageId` case alone: `@JsonSetter(nulls = Nulls.FAIL)` on the record component (→ `HttpMessageNotReadableException` → the empty 400).

### Q40: Unknown customer aborts the whole DayHasPassed run

- **Found in:** Phase 7.
- **Description:** On `DayHasPassed`, the NotificationService loads the customer of each group of today's jobs. For a job whose customer was never registered (the `CustomerRegistered` was lost, or the job arrived first), `GetCustomerAsync` returns `null` and `customer.Name` throws a `NullReferenceException`. The catch-all logs it and acks the `DayHasPassed` (Q14). So the reminders of all customers after that one (in group order) are not sent that day, and their jobs stay in the table (see Q41).
- **.NET:** `src/NotificationService/NotificationWorker.cs` (`HandleAsync(DayHasPassed)`).
- **Java status:** ported (a `NullPointerException`, same effect).
- **Fix:** Skip (and log) the jobs of unknown customers, and continue with the next customer. The InvoiceService has the same bug with a worse effect: see Q52.

### Q41: Stale notification jobs are never cleaned up

- **Found in:** Phase 7.
- **Description:** The NotificationService deletes a job only when its reminder is sent (on the `DayHasPassed` of its day) or when it is finished. A job whose day passes without a `DayHasPassed` (the TimeService fires 24h after its start, Q3, or a service was down), or whose reminder was not sent because of Q40, stays in `MaintenanceJob` forever: it is never "today" again.
- **.NET:** `src/NotificationService/NotificationWorker.cs`, `src/NotificationService/Repositories/SqlServerNotificationRepository.cs`.
- **Java status:** ported.
- **Fix:** On `DayHasPassed`, also delete jobs with `StartTime` before today (or send late reminders for them, if that is wanted).

### Q42: A failed DayHasPassed publish terminates the .NET TimeService

- **Found in:** Phase 2.
- **Description:** In .NET the TimeService loop is an `async void` method. When `PublishMessageAsync` fails (e.g. RabbitMQ is restarting: the channel throws `AlreadyClosedException` while auto-recovery runs), the exception escapes the `async void` method and is rethrown on the thread pool, which **terminates the process**. Compose has no restart policy for `timeservice`, so no `DayHasPassed` is published again until someone restarts it. `_lastCheck` was already moved on, so that day's event is lost either way.
- **.NET:** `src/TimeService/TimeWorker.cs` (`private async void Worker()`, `await _messagePublisher.PublishMessageAsync(...)`).
- **Java status:** platform difference (accepted 2026-11-26): the failure is caught and logged at ERROR ("Error publishing DayHasPassed."), the checks continue, and the next `DayHasPassed` follows a day later (the failed day is lost, as in .NET). Letting the exception propagate is not an option: a `ScheduledExecutorService` would silently cancel all further checks, leaving a running process that never publishes again (worse than .NET's crash, because nothing shows it). Exiting the process deliberately was rejected as reproducing an outage. Unit test `TimeWorkerTest.checkDayHasPassed_PublishFails_LogsAndKeepsCheckingAndThatDayIsLost`.
- **Fix:** Move `lastCheck` on only after a successful publish (so the next check retries), and, in .NET, use a `BackgroundService` whose loop catches and logs.

### Q43: Unicode case folding of three letters differs

- **Found in:** Phase 4.
- **Description:** With `CASE_INSENSITIVE | UNICODE_CHARACTER_CLASS` (Q36), Java treats `ſ` (U+017F, long s), `ı` (U+0131, dotless i) and `İ` (U+0130, I with dot) as case variants of `s`/`i`, so they match `[a-z]` in the license-number regex. .NET's `RegexOptions.IgnoreCase` rejects all three under the invariant culture (the container default); under en-NL it accepts `İ` but still rejects the other two. Verified on .NET 10 and Java 25.
- **.NET:** `src/VehicleManagementAPI/Controllers/VehiclesController.cs`, `src/WorkshopManagementAPI/Domain/ValueObjects/LicenseNumber.cs`.
- **Java status:** platform difference (exotic input, no functional impact). Pinned by `LicenseNumberPatternTest.isValidLicenseNumber_SpecialCaseFoldingLetters_AcceptedUnlikeDotNet`.
- **Fix:** The same as Q36's: accept ASCII only (`[A-Za-z]`, `[0-9]`, `\z`) in both stacks.

### Q44: 400 text with Accept: application/json

- **Found in:** Phase 4.
- **Description:** The VehicleManagementAPI answers an invalid license number with `BadRequest("The specified license-number '...' was not in the correct format.")`. With no `Accept` header, `*/*` or `text/plain`, both stacks return `text/plain` with the bare text (verified). ASP.NET Core negotiates the content type: `Accept: application/json` gives the text as a JSON **string** (`"The specified ..."`), and an unsupported type (`application/xml`) falls back to `text/plain`. Spring writes the bare text with the requested type: `application/json` (so the body is not valid JSON) or `application/xml`. No known impact: the WebApp ignores the 400 body, and curl and browsers send `*/*`. (The charset casing also differs: `charset=utf-8` vs `charset=UTF-8`; cosmetic.)
- **.NET:** `src/VehicleManagementAPI/Controllers/VehiclesController.cs` (`RegisterAsync`).
- **Java status:** platform difference (accepted 2026-11-26). The alternatives were pinning the 400 to `text/plain` (one line) or emulating ASP.NET's negotiation (exact parity, about 15 lines).
- **Fix:** If parity is ever needed: JSON-encode the text when the client prefers `application/json`, otherwise `text/plain`.

### Q45: Route date notations

- **Found in:** Phase 6c.
- **Description:** The planning date in the WorkshopManagementAPI routes is a `DateTime` parameter. ASP.NET Core binds route values with `DateTime.Parse` in the invariant culture, so `2026-11-26` and `2026-11-26T10:00` are valid, but also `11-26-2026` or `Nov 26 2026` (verified: `POST .../11-26-2026/jobs` → 201; `26-11-2026` → 400).
- **.NET:** `src/WorkshopManagementAPI/Controllers/WorkshopPlanningController.cs` (all actions).
- **Java status:** platform difference (accepted 2026-11-26): `WorkshopPlanningController.parsePlanningDate` accepts an ISO date or an ISO date-time (time dropped); other notations are invalid (400, or the `0001-01-01` lookup of Q46). The WebApp sends `yyyy-MM-dd`. Emulating .NET's invariant `DateTime.Parse` was rejected as much code for inputs nobody sends.
- **Fix:** Accept `yyyy-MM-dd` only, in both versions (a route constraint).

### Q46: GET planning ignores an invalid date

- **Found in:** Phase 6c.
- **Description:** `GetByDate` has no `ModelState.IsValid` check (the other three actions have one), so an unbindable date becomes `DateTime.MinValue` and the action returns the planning of `0001-01-01` (normally a 404) instead of a 400.
- **.NET:** `src/WorkshopManagementAPI/Controllers/WorkshopPlanningController.cs` (`GetByDate`).
- **Java status:** ported: an invalid date is looked up as `LocalDate.of(1, 1, 1)` (`DATE_TIME_MIN_VALUE`); unit test `getByDate_InvalidDate_LooksUpThePlanningOfDateTimeMinValue`.
- **Fix:** Check `ModelState` and return 400.

### Q47: Route GUID formats

- **Found in:** Phase 6c.
- **Description:** .NET binds a `Guid` route value with `Guid.Parse`, which also accepts the 32-digit form without dashes and the braced/parenthesized forms. `java.util.UUID` parses only the dashed form, so those requests get 400 in Java and 200 in .NET (verified on `GET .../jobs/{jobId}`). The WebApp sends the dashed form.
- **.NET:** `src/WorkshopManagementAPI/Controllers/WorkshopPlanningController.cs` (`jobId` parameters).
- **Java status:** platform difference.
- **Fix:** None needed; optionally accept only the dashed form in .NET too.

### Q48: Event-store connect retry reports to the console

- **Found in:** Phase 6b.
- **Description:** `GetByIdAsync`/`SaveAsync` retry `conn.OpenAsync()` 5 × 5 s per request and report each failure with `Console.WriteLine("Error connecting to DB. Retrying in 5 sec.")`, so it never reaches Seq (the startup retry uses `Log.Error`). The retry also keeps the HTTP request waiting for up to 25 s.
- **.NET:** `src/WorkshopManagementAPI/Repositories/SqlServerWorkshopPlanningEventSourceRepository.cs`.
- **Java status:** fixed in Java for the logging (like Q31): the `Retry` helper logs with `log.error`, so it reaches Seq. The retry itself is ported.
- **Fix:** `Log.Error`, and fail fast in a request (the pool's connect timeout is enough).

### Q49: Concurrent creation of a new planning

- **Found in:** Phase 6b.
- **Description:** The optimistic-concurrency check only covers existing plannings (`update ... where [CurrentVersion] = ...`). When two requests plan the first job of the same day at the same time, both see no planning and both `insert WorkshopPlanning`; the second fails with a primary-key violation, which is not a `ConcurrencyException`, so it is an unhandled 500 instead of the "Unable to save changes" path. The data stays consistent (the transaction rolls back). Verified with 3 parallel POSTs on a new date: 1 × 201, 2 × 500 with `Violation of PRIMARY KEY constraint ... dbo.WorkshopPlanning`. (Concurrent saves of an *existing* planning do take the concurrency path: 8 parallel POSTs gave 4 × 201 and 4 × 500 "Unable to save changes".)
- **.NET:** `src/WorkshopManagementAPI/Repositories/SqlServerWorkshopPlanningEventSourceRepository.cs` (`SaveAsync`).
- **Java status:** ported.
- **Fix:** Translate a duplicate key on the insert into a `ConcurrencyException`.

### Q50: A job can be planned on another day than its planning

- **Found in:** Phase 6c.
- **Description:** The business rule only checks that a job's start and end fall on the same day, not that this day is the planning's date. So `POST /api/workshopplanning/2030-01-06/jobs` with a job on 2030-01-07 is stored in the planning of 2030-01-06 (verified: 201). The EventHandler derives the read model's `WorkshopPlanningDate` from the job's start time (`e.StartTime.Date`), so the read model files the job under 2030-01-07 while the event store has it in the planning of 2030-01-06. The job is invisible in `GET .../2030-01-07` and in that day's overlap rules.
- **.NET:** `src/WorkshopManagementAPI/Domain/BusinessRules/MaintenanceJobRules.cs` (`PlannedMaintenanceJobShouldFallWithinOneBusinessDay`), `src/WorkshopManagementEventHandler/EventHandlerWorker.cs` (line 154).
- **Java status:** ported.
- **Fix:** A business rule that the job's date equals the planning date (409).

### Q51: EventData in a non-Unicode text column

- **Found in:** Phase 6b.
- **Description:** The event store's `EventData` column is `text`, so the JSON is converted to the database code page (SQL_Latin1_General_CP1_CI_AS → Windows-1252). Characters outside it are replaced by a best fit or `?`. The published event and the 201 response still have the original text, but every later read (a GET, and the replay before the next command) has the mangled one. Verified: the description `Łódź 東京 €` becomes `Lódz ?? €` after a GET, while the audit log has the original. `text` is also deprecated in SQL Server.
- **.NET:** `src/WorkshopManagementAPI/Repositories/SqlServerWorkshopPlanningEventSourceRepository.cs` (the DDL).
- **Java status:** ported (same DDL).
- **Fix:** `nvarchar(max)` for `EventData`.

### Q52: An unknown customer blocks invoicing, every day

- **Found in:** Phase 8. Related to Q40.
- **Description:** On `DayHasPassed`, `GetCustomerAsync` returns `null` for a job whose customer was never registered in the Invoicing database (a lost or late `CustomerRegistered`), and `customer.CustomerId` throws a `NullReferenceException`. The catch-all logs it and acks (Q14), so the customers after it (in group order, i.e. the order in which SQL Server returns the jobs; there is no `ORDER BY`) are not invoiced. Unlike Q40 in the NotificationService, this repeats **every day**: the orphan job is never marked as invoiced, so every run aborts at the same place.
- **.NET:** `src/InvoiceService/InvoiceWorker.cs` (`HandleAsync(DayHasPassed)`).
- **Java status:** ported (a `NullPointerException`); unit test `dayHasPassed_UnknownCustomer_AbortsTheRunForAllLaterCustomers`.
- **Fix:** Skip (and log) the jobs of unknown customers.

### Q53: Invoice HTML is not encoded

- **Found in:** Phase 8.
- **Description:** The customer's name and address and the job's description and license number are inserted into the invoice HTML as is, so `<`, `>` or `&` in, for example, a description changes the markup: HTML injection into a mail that goes to the printing company.
- **.NET:** `src/InvoiceService/InvoiceWorker.cs` (`SendInvoice`).
- **Java status:** fixed in Java (2026-11-26). Phase 8 first ported it (pinned by the golden-file test with the description `Oil change <b>&</b> check`). Now every value inserted into the invoice HTML is encoded with `HtmlEncoder.encode` (a hand-written class of about 10 lines: Spring's `HtmlUtils` is in spring-web, which the InvoiceService does not use). It replaces `& < > " '` with `&amp; &lt; &gt; &quot; &#39;`, keeps everything else (including non-ASCII, the body is UTF-8) and turns `null` into an empty string, as before. Where (architect's choice):
  - Customer name, address, postal code, city and the invoice id: when the mail body is built (`InvoiceWorker.sendInvoice`).
  - Job description and license number: when the specification lines are built, so the stored `Invoice.Specification` is consistently HTML (it already contained `&euro;`). The alternative, encoding only in the mail and storing the raw text, was declined: the stored line would stay a mix of raw text and HTML.
- **Behavior change:**
  - Mail body: `<`, `>`, `&`, `"` and `'` in customer or job data show up as text instead of changing the markup (e.g. `Oil change &lt;b&gt;&amp;&lt;/b&gt; check`, rendered as "Oil change <b>&</b> check"). An apostrophe, as in `'s-Hertogenbosch`, is now `&#39;s-Hertogenbosch` in the source; it renders the same.
  - Database: new invoices store the encoded description and license number in `Invoice.Specification`. Existing rows are not touched, so older rows can still contain raw text.
  - Mail subject: unchanged and not encoded, because it is plain text (MIME-encoded by the mail library), not HTML.
  - Golden file `invoice-body-2.html` regenerated: only the `Oil change ...` line changed.
  - Tests: `HtmlEncoderTest`; in `InvoiceWorkerOutputTests`, `dayHasPassed_HtmlCharactersInCustomerData_AreEncodedInTheMailBodyButNotInTheSubject` (new), the stored specification in `dayHasPassed_StoresTheExpectedInvoices`, and the golden-file test.
- **Fix (.NET):** `WebUtility.HtmlEncode` (or `HtmlEncoder.Default.Encode`) on every inserted value; for the job data, when the specification is built.

### Q54: Invoice prints the raw duration

- **Found in:** Phase 8.
- **Description:** The specification line `Duration: {TotalHours} hour` prints the `double` as is: `0.3333333333333333 hour` for 20 minutes, `2 hour` (singular). Cosmetic.
- **.NET:** `src/InvoiceService/InvoiceWorker.cs` (`HandleAsync(DayHasPassed)`).
- **Java status:** ported (same text; see the porting guide on `double.ToString()`).
- **Fix:** Format as hours and minutes, or with 2 decimals.

### Q55: Banner is sent as application/octet-stream

- **Found in:** Phase 8.
- **Description:** .NET's `new Attachment(fileName)` does not derive a media type from the file extension, so the inline banner is sent as `application/octet-stream; name=banner.jpg`, without a file name in the `Content-Disposition`. Mail clients still show it (MailDev infers `image/jpeg` from the name). Cosmetic.
- **.NET:** `src/InvoiceService/InvoiceWorker.cs` (`SendInvoice`).
- **Java status:** ported (`SmtpEmailCommunicator` builds the same MIME structure).
- **Fix:** `new Attachment(path, MediaTypeNames.Image.Jpeg)`.

### Q56: Plan job: API errors other than 409 are swallowed

- **Found in:** Phase 9.
- **Description:** `RegisterMaintenanceJob` wraps the refdata lookups and the plan call in `catch (ApiException ex) { if (ex.StatusCode == HttpStatusCode.Conflict) { ... } }`. Any other error status (a 400 or 500 of the plan call, a non-404 error of the lookups) falls through to `RedirectToAction("Index")`, so the user sees the day planning as if the job had been planned. Seen live: the .NET WebApp against the Java API got a 500 and answered with a 302 to the planning. (Connection errors are not `ApiException`s; they go to the retry of Q60.)
- **.NET:** `src/WebApp/Controllers/WorkshopManagementController.cs` (`RegisterMaintenanceJob`).
- **Java status:** ported: `WorkshopManagementController` catches `RestClientResponseException` and handles only the 409. Unit test `registerMaintenanceJob_OtherErrorStatus_IsIgnoredAndTheDayIsShown`.
- **Fix:** Show an error (or rethrow) for every status other than 409.

### Q57: Register vehicle: owner list lost after a validation error

- **Found in:** Phase 9.
- **Description:** The invalid-form branch of `VehicleManagementController.Register` returns `View("New", inputModel)` without repopulating `Customers`, so the owner select is empty and the form cannot be completed without reloading the page. The workshop controller does repopulate its vehicle list in the same situation. Verified: .NET and Java render the same empty select.
- **.NET:** `src/WebApp/Controllers/VehicleManagementController.cs` (`Register`).
- **Java status:** ported, with a comment in `VehicleManagementController` and `vehiclemanagement/new.html`. Unit test `register_InvalidForm_ShowsTheFormAgain_WithoutTheOwnerList`.
- **Fix:** Reload the customers in the invalid-form branch.

### Q58: Finish job: empty actual times pass validation, then fail

- **Found in:** Phase 9.
- **Description:** `WorkshopManagementFinishViewModel.ActualStartTime`/`ActualEndTime` are `DateTime?` without `[Required]` (so the form has no `data-val-required` either). An empty field passes validation, then `.Value` throws an `InvalidOperationException` inside the resiliency helper: 6 attempts, then "Workshop Management - offline". Verified in .NET.
- **.NET:** `src/WebApp/ViewModels/WorkshopManagementDetailsFinishModel.cs` (the class `WorkshopManagementFinishViewModel`), `src/WebApp/Controllers/WorkshopManagementController.cs` (`FinishMaintenanceJob`).
- **Java status:** ported: no `@NotNull` on the two fields; the `null` fails inside the helper. Unit test `finishMaintenanceJob_NoEndTime_PassesValidationThenFails_OfflineView`.
- **Fix:** `[Required]` on both fields.

### Q59: Anti-forgery token is emitted but never validated

- **Found in:** Phase 9.
- **Description:** The form tag helper adds a `__RequestVerificationToken` field and the antiforgery cookie to every `<form method="post">`, but nothing validates them: `AddMvc()` registers no `AutoValidateAntiforgeryTokenAttribute`, and no action has `[ValidateAntiForgeryToken]`. Verified: a POST without token and cookie is accepted. So the WebApp has no CSRF protection, while the markup suggests it has.
- **.NET:** `src/WebApp/Program.cs` (`AddMvc`), `src/WebApp/Controllers/*.cs` (no attribute anywhere).
- **Java status:** not ported (accepted 2026-11-26): Java emits no token and validates none, which is the same protection level without the dead token. Emitting a token that nobody checks would suggest a protection that is not there.
- **Fix (both):** Validate the token. In Java that is Spring Security's CSRF support, which is a library decision.

### Q60: Retries re-send POSTs and turn permanent errors into "offline"

- **Found in:** Phase 9.
- **Description:** `ResiliencyHelper` retries the **whole action** 5 times, without delay, for **any** exception. So a register is POSTed up to 6 times (not idempotent), and errors that will never go away end in the area's Offline view, which tells the user that the module is down: the API's 400 for a license number it rejects, a 500 for a duplicate customer id, a `NullReferenceException` for an unknown vehicle (see also Q61).
- **.NET:** `src/WebApp/Controllers/ResiliencyHelper.cs`, used by every controller action that calls an API.
- **Java status:** ported: `ResiliencyHelper` on `RetryTemplate` with `maxRetries(5)` and `Duration.ZERO` ([porting guide, WB5](porting-guide.md#wb5-polly--retrytemplate--fallback-resiliencyhelper)). Unit tests `register_ApiRejectsTheLicenseNumber_RetriesFiveTimesThenShowsTheOfflineView`, `register_ApiFails_RetriesFiveTimesThenShowsTheOfflineView` and `ResiliencyHelperTest`.
- **Fix:** Retry only transient errors (connection failures; 5xx on idempotent calls), with backoff, and show validation errors to the user.

### Q61: Unknown ids: error page or Offline page

- **Found in:** Phase 9. Related to Q60.
- **Description:** The four details-like pages treat an unknown id differently. Customer details and job details render the generic error page (500): the API's 404 becomes `null`, and the **view** dereferences it while rendering, outside the resiliency helper. Vehicle details and job finish show the Offline view: the **action** dereferences the `null` (`vehicle.OwnerId`, `job.Id`) inside the helper, so it is retried 5 times first. Verified in .NET for all four.
- **.NET:** `src/WebApp/Controllers/CustomerManagementController.cs` and `WorkshopManagementController.cs` (`Details`), `VehicleManagementController.cs` (`Details`), `WorkshopManagementController.cs` (`Finish`); the views in `src/WebApp/Views/*/Details.cshtml`.
- **Java status:** ported. Unit tests `details_UnknownCustomer_ApiReturnsNull_TheViewFailsWhileRendering` and `finish_UnknownJob_RetriesFiveTimesThenShowsTheOfflineView`, among others.
- **Fix:** A "not found" page (404) for all four.

### Q62: UI test: the Finish page object clicks a nonexistent CancelButton

- **Found in:** Phase 9 (affects Phase 10).
- **Description:** `FinishMaintenanceJobPage.CancelAsync` clicks `#CancelButton`, but the Finish view's cancel link has `id="BackButton"` (its submit button is `CompleteButton`). The scenario never calls this `CancelAsync` (only those of the three register pages), so the test passes.
- **.NET:** `src/UITest/PageModel/Pages/WorkshopManagement/FinishMaintenanceJobPage.cs` (line 29) vs `src/WebApp/Views/WorkshopManagement/Finish.cshtml` (line 31).
- **Java status:** WebApp: ported, the link stays `BackButton` (`UiTestElementIdsTest` pins it). Phase 10: fixed in the Java UI test (decided 2026-11-26): `FinishMaintenanceJobPage.cancel()` clicks `#BackButton`, so the page object works if a future scenario calls it. Only test code changes; the app does not.
- **Fix:** Click `#BackButton` in the page object.

### Q63: Unpinned front-end build in the .NET image

- **Found in:** Phase 9.
- **Description:** The repository has npm's `package-lock.json` and a committed `wwwroot/dist`, but the Dockerfile runs `pnpm install`. Without a pnpm lockfile, the versions are resolved anew on every image build. And `.dockerignore` excludes `dist/`, so the committed bundle is never used in Docker (and can go stale).
- **.NET:** `src/WebApp/Dockerfile`, `src/WebApp/.dockerignore`, `src/WebApp/package-lock.json`, `src/WebApp/wwwroot/dist/`.
- **Java status:** fixed in Java (accepted 2026-11-26): `pnpm-lock.yaml` is committed and the image runs `pnpm install --frozen-lockfile` (the lockfile was part of the plan). `src/main/resources/static/dist` is a build output: git-ignored and rebuilt by Docker and `pnpm build`, so `Assets/` is the only source. The alternative is to commit it, like .NET's `wwwroot/dist`: `mvn spring-boot:run` would then work without Node, but the bundle can go stale.
- **Fix (.NET):** Commit a `pnpm-lock.yaml`, install with `--frozen-lockfile`, and either stop committing `wwwroot/dist` or use it.

### Q64: WebApp date and time binding accepts fewer notations

- **Found in:** Phase 9. The same kind of difference as Q45 (which covers the WorkshopManagementAPI routes).
- **Description:** The WebApp binds its `DateTime` values with .NET's model binding (`DateTime.Parse`, invariant culture), which accepts many notations:
  - the time fields of the New and Finish forms (`StartTime`, `EndTime`, `ActualStartTime`, `ActualEndTime`) also accept `8:00 PM`, `2026-11-26T10:00`, ... (verified);
  - the `planningDate` query parameter of the workshop pages also accepts e.g. `11-26-2026` (the same binder as in Q45; not verified separately).

  Java accepts `H:mm[:ss]` for the time fields (`08:00`, `8:00`, `08:00:00`; anything else gets "The value 'x' is not valid for Start Time.") and ISO dates or date-times for `planningDate` (anything else is treated as missing, as an unreadable value is in .NET). The browser's time input and the WebApp's own links always send these forms.
- **.NET:** `src/WebApp/ViewModels/WorkshopManagementNewViewModel.cs`, `WorkshopManagementDetailsFinishModel.cs`, `src/WebApp/Controllers/WorkshopManagementController.cs` (the `planningDate` parameters).
- **Java status:** platform difference (accepted 2026-11-26). Emulating .NET's invariant `DateTime.Parse` was not considered worth the code, as for Q45.
- **Fix:** Accept one notation per field, in both versions.

### Q65: WebApp texts with typos

- **Found in:** Phase 9.
- **Description:** The vehicle Offline view says "Unfortunately the verhicle management module is offline at the moment. Try again soon.", and the resiliency helper logs "Error occured during request-execution. Polly will retry/fallback." Cosmetic.
- **.NET:** `src/WebApp/Views/VehicleManagement/Offline.cshtml` (line 6), `src/WebApp/Controllers/ResiliencyHelper.cs`.
- **Java status:** ported (same texts, including "Polly", so both stacks read the same in Seq).
- **Fix:** "vehicle", "occurred".

### Q66: GET on a POST-only action: 404 (.NET) vs 405 (Spring)

- **Found in:** Phase 9.
- **Description:** A `GET` on a POST-only action (e.g. `/customermanagement/register`) is a 404 in .NET, because conventional routing takes `[HttpPost]` into account when it matches, and a 405 in Spring. Both have an empty body.
- **.NET:** `src/WebApp/Program.cs` (`UseMvc` with the default route), `[HttpPost]` actions in `src/WebApp/Controllers/*.cs`.
- **Java status:** platform difference (accepted 2026-11-26).
- **Fix:** None needed (405 is the more accurate answer).

### Q67: WorkshopManagementNewViewModel.Id is dead

- **Found in:** Phase 9.
- **Description:** `WorkshopManagementController.New()` generates an `Id` (`Guid.NewGuid()`) for the view model, but the form does not post it, and `RegisterMaintenanceJob` creates a new job id for the command.
- **.NET:** `src/WebApp/Controllers/WorkshopManagementController.cs` (`New`, `RegisterMaintenanceJob`), `src/WebApp/ViewModels/WorkshopManagementNewViewModel.cs`.
- **Java status:** ported (generated and unused, with a comment).
- **Fix:** Remove the property, or post it and use it as the job id (which would make a repeated POST idempotent; see Q60).

### Q68: UI test EventProcessingDelay is never used

- **Found in:** Phase 10.
- **Description:** `TestConstants.EventProcessingDelay` (2 s) is documented as the time the WorkshopManagementEventHandler needs to replicate customers and vehicles into the `WorkshopManagement` read model, but no code uses it. The scenario registers a vehicle and then, a few page navigations later, selects it on the "schedule maintenance" page, whose vehicle list comes from that read model. It passes only because those navigations take longer than the replication (milliseconds over RabbitMQ). On a slow machine the option is missing and `SelectOptionAsync` times out after 30 s.
- **.NET:** `src/UITest/TestConstants.cs`, `src/UITest/ScenarioTests.cs`.
- **Java status:** ported (pending review): `TestConstants.EVENT_PROCESSING_DELAY` exists and is unused, with a comment at the spot in `ScenarioTests` where it would apply. The scenario passed 3 runs in a row in Phase 10 without it.
- **Fix:** Before opening the "schedule maintenance" page, wait until the vehicle is in the read model, e.g. poll `GET /api/refdata/vehicles/{licenseNumber}` on the WorkshopManagementAPI (better than a fixed sleep), or reload the page until the option is there.

### Q69: UI test hard-codes a headed Microsoft Edge

- **Found in:** Phase 10.
- **Description:** `PitstopApp.CreateAsync` launches `Channel = "msedge"` with `Headless = false`. The test needs an installed Microsoft Edge and a desktop session, so it cannot run on a build server or in a container, and it opens a browser window on every run.
- **.NET:** `src/UITest/PageModel/PitstopApp.cs` (`CreateAsync`).
- **Java status:** fixed in Java (pending review; configurable, because the plan asks for headless runs with the Chromium build installed by the Playwright CLI): `TestConstants.HEADLESS` (default `true`) and `TestConstants.BROWSER_CHANNEL` (default empty, which means Playwright's Chromium). `-Dpitstop.uitest.headless=false -Dpitstop.uitest.browser-channel=msedge` gives the .NET behavior.
- **Fix:** (Java: done.) .NET: read both from configuration or an environment variable.

### Q70: UI test PitstopApp ignores its testrunId

- **Found in:** Phase 10.
- **Description:** `PitstopApp.CreateAsync(testrunId, startUrl)` and the private constructor take a `testrunId`, but never use it (it is probably meant for screenshot file names or a trace).
- **.NET:** `src/UITest/PageModel/PitstopApp.cs`.
- **Java status:** ported (pending review): the parameter is kept, so the scenario code stays the same in both versions, with a comment that it is unused.
- **Fix:** Remove the parameter, or use it (e.g. as the prefix of screenshot or trace file names).

---

## Backlog items for the Java port

### B1: Maven vulnerability scanning

- **Description:** The owner's tooling principle is to scan dependencies whenever a package manager is used. For the WebApp's front-end dependencies this is `pnpm audit`. For Maven, scanning is **skipped for now**.
- **Java status:** todo.
- **Fix:** Add a dependency vulnerability scan to the Maven builds (e.g. the OWASP Dependency-Check Maven plugin, or a scanner in CI), and record findings here.

### B2: Demo secrets inline

- **Description:** As in .NET, the demo credentials (SQL Server SA password, RabbitMQ `rabbitmquser` password) are inline in the `application-*.yml` files and in `docker-compose.yml`, with a README note.
- **Java status:** todo.
- **Fix:** Move the secrets to an untracked `.env` file / environment variables (Compose `env_file`) or Docker secrets, and reference them from the config with placeholders.
