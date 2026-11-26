package nl.pitstop.workshopmanagementapi.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import nl.pitstop.workshopmanagementapi.commandhandlers.FinishMaintenanceJobCommandHandler;
import nl.pitstop.workshopmanagementapi.commandhandlers.PlanMaintenanceJobCommandHandler;
import nl.pitstop.workshopmanagementapi.commands.FinishMaintenanceJob;
import nl.pitstop.workshopmanagementapi.commands.PlanMaintenanceJob;
import nl.pitstop.workshopmanagementapi.domain.entities.WorkshopPlanning;
import nl.pitstop.workshopmanagementapi.domain.exceptions.BusinessRuleViolationException;
import nl.pitstop.workshopmanagementapi.domain.exceptions.InvalidValueException;
import nl.pitstop.workshopmanagementapi.domain.exceptions.MaintenanceJobNotFoundException;
import nl.pitstop.workshopmanagementapi.events.CustomerInfo;
import nl.pitstop.workshopmanagementapi.events.MaintenanceJobFinished;
import nl.pitstop.workshopmanagementapi.events.MaintenanceJobPlanned;
import nl.pitstop.workshopmanagementapi.events.VehicleInfo;
import nl.pitstop.workshopmanagementapi.events.WorkshopPlanningCreated;
import nl.pitstop.workshopmanagementapi.repositories.ConcurrencyException;
import nl.pitstop.workshopmanagementapi.repositories.EventSourceRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Web-layer tests for {@link WorkshopPlanningController}: the routes, status codes, headers and bodies of the
 * controller, with the repository and the command handlers mocked.
 *
 * <p>Unhandled exceptions (the 500s of known issue Q2 and of an {@code InvalidValueException}) are not turned into a
 * response by MockMvc, which has no servlet error page; those tests assert that the exception leaves the controller
 * (a running server answers 500).
 */
@WebMvcTest(WorkshopPlanningController.class)
class WorkshopPlanningControllerTest {

    private static final LocalDate DATE = LocalDate.of(2026, 11, 26);
    private static final UUID JOB_ID = UUID.fromString("0b6f1a5e-7c2d-4e8f-9a3b-5d4c6e7f8a9b");
    private static final UUID FINISHED_JOB_ID = UUID.fromString("1c7a2b6f-8d3e-4f9a-8b4c-6e5d7f8a9b0c");

    // Same content as contracts/samples/commands/PlanMaintenanceJob.json.
    private static final String PLAN_MAINTENANCE_JOB_JSON = """
            {
              "messageId": "9f1a3b5c-0d2e-4f4a-8b8c-9d0e1f2a3be8",
              "messageType": "PlanMaintenanceJob",
              "jobId": "0b6f1a5e-7c2d-4e8f-9a3b-5d4c6e7f8a9b",
              "startTime": "2026-11-26T08:00:00",
              "endTime": "2026-11-26T11:00:00",
              "customerInfo": {
                "id": "3f8a1c2e9b7d4e6fa0c5d3b2e1f4a6c7",
                "name": "Jan Jansen",
                "telephoneNumber": "+31612345678"
              },
              "vehicleInfo": {
                "licenseNumber": "AB-123-C",
                "brand": "Volkswagen",
                "type": "Golf"
              },
              "description": "Replace front brake pads"
            }
            """;

    // Same content as contracts/samples/commands/FinishMaintenanceJob.json.
    private static final String FINISH_MAINTENANCE_JOB_JSON = """
            {
              "messageId": "a02b4c6d-1e3f-4a5b-9c9d-0e1f2a3b4cf9",
              "messageType": "FinishMaintenanceJob",
              "jobId": "0b6f1a5e-7c2d-4e8f-9a3b-5d4c6e7f8a9b",
              "startTime": "2026-11-26T08:15:00",
              "endTime": "2026-11-26T11:30:00",
              "notes": "Front brake pads replaced. Windscreen washer fluid topped up."
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EventSourceRepository<WorkshopPlanning> planningRepository;

    @MockitoBean
    private PlanMaintenanceJobCommandHandler planMaintenanceJobCommandHandler;

    @MockitoBean
    private FinishMaintenanceJobCommandHandler finishMaintenanceJobCommandHandler;

    // ---- GET /api/workshopplanning/{planningDate}

    @Test
    void getByDate_ExistingPlanning_Returns200WithThePlanningInTheExpectedShape() throws Exception {
        when(planningRepository.getById("2026-11-26")).thenReturn(planningWithTwoJobs());

        String body = mockMvc.perform(get("/api/workshopplanning/{planningDate}", "2026-11-26"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value("2026-11-26T00:00:00"))
                .andExpect(jsonPath("$.jobs.length()").value(2))
                .andExpect(jsonPath("$.jobs[0].id").value(JOB_ID.toString()))
                .andExpect(jsonPath("$.jobs[0].startTime").value("2026-11-26T08:00:00"))
                .andExpect(jsonPath("$.jobs[0].endTime").value("2026-11-26T11:00:00"))
                .andExpect(jsonPath("$.jobs[0].vehicle.licenseNumber").value("AB-123-C"))
                .andExpect(jsonPath("$.jobs[0].vehicle.brand").value("Volkswagen"))
                .andExpect(jsonPath("$.jobs[0].vehicle.type").value("Golf"))
                .andExpect(jsonPath("$.jobs[0].customer.customerId").value("3f8a1c2e9b7d4e6fa0c5d3b2e1f4a6c7"))
                .andExpect(jsonPath("$.jobs[0].customer.name").value("Jan Jansen"))
                .andExpect(jsonPath("$.jobs[0].customer.telephoneNumber").value("+31612345678"))
                .andExpect(jsonPath("$.jobs[0].description").value("Replace front brake pads"))
                .andExpect(jsonPath("$.jobs[0].status").value("Planned"))
                .andExpect(jsonPath("$.jobs[1].actualStartTime").value("2026-11-26T12:15:00"))
                .andExpect(jsonPath("$.jobs[1].actualEndTime").value("2026-11-26T13:30:00"))
                .andExpect(jsonPath("$.jobs[1].notes").value("Done."))
                .andExpect(jsonPath("$.jobs[1].status").value("Completed"))
                .andReturn().getResponse().getContentAsString();

        // Known issue (Q4): ownerId is never filled. Nulls are written.
        assertThat(body).contains("\"ownerId\":null", "\"actualStartTime\":null", "\"actualEndTime\":null",
                "\"notes\":null");
        // The properties in the order of the DTO records.
        assertThat(body).containsSubsequence("\"date\"", "\"jobs\"", "\"id\"", "\"startTime\"", "\"endTime\"",
                "\"vehicle\"", "\"licenseNumber\"", "\"brand\"", "\"type\"", "\"ownerId\"", "\"customer\"",
                "\"customerId\"", "\"name\"", "\"telephoneNumber\"", "\"description\"", "\"actualStartTime\"",
                "\"actualEndTime\"", "\"notes\"", "\"status\"");
    }

    @Test
    void getByDate_UnknownPlanning_Returns404() throws Exception {
        mockMvc.perform(get("/api/workshopplanning/{planningDate}", "2026-11-27"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(""));

        verify(planningRepository).getById("2026-11-27");
    }

    @Test
    void getByDate_InvalidDate_LooksUpThePlanningOfTheMinimumDate() throws Exception {
        // Known issue (Q46): an unparsable date becomes 0001-01-01 → 404.
        mockMvc.perform(get("/api/workshopplanning/{planningDate}", "notadate"))
                .andExpect(status().isNotFound());

        verify(planningRepository).getById("0001-01-01");
    }

    @Test
    void getByDate_DateWithTime_UsesTheDateOnly() throws Exception {
        // 2026-11-26T10:00 is accepted, and the planning id is "2026-11-26".
        mockMvc.perform(get("/api/workshopplanning/{planningDate}", "2026-11-26T10:00"))
                .andExpect(status().isNotFound());

        verify(planningRepository).getById("2026-11-26");
    }

    // ---- GET /api/workshopplanning/{planningDate}/jobs/{jobId}

    @Test
    void getMaintenanceJob_ExistingJob_Returns200WithTheJob() throws Exception {
        when(planningRepository.getById("2026-11-26")).thenReturn(planningWithTwoJobs());

        mockMvc.perform(get("/api/workshopplanning/{planningDate}/jobs/{jobId}", "2026-11-26", FINISHED_JOB_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(FINISHED_JOB_ID.toString()))
                .andExpect(jsonPath("$.notes").value("Done."))
                .andExpect(jsonPath("$.status").value("Completed"));
    }

    @Test
    void getMaintenanceJob_UnknownJob_Returns404() throws Exception {
        when(planningRepository.getById("2026-11-26")).thenReturn(planningWithTwoJobs());

        mockMvc.perform(get("/api/workshopplanning/{planningDate}/jobs/{jobId}", "2026-11-26", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(content().string(""));
    }

    @Test
    void getMaintenanceJob_UnknownPlanning_Returns404() throws Exception {
        mockMvc.perform(get("/api/workshopplanning/{planningDate}/jobs/{jobId}", "2026-11-26", JOB_ID))
                .andExpect(status().isNotFound())
                .andExpect(content().string(""));
    }

    @Test
    void getMaintenanceJob_InvalidDate_Returns400() throws Exception {
        mockMvc.perform(get("/api/workshopplanning/{planningDate}/jobs/{jobId}", "notadate", JOB_ID))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(""));

        verifyNoInteractions(planningRepository);
    }

    @Test
    void getMaintenanceJob_InvalidJobId_Returns400() throws Exception {
        mockMvc.perform(get("/api/workshopplanning/{planningDate}/jobs/{jobId}", "2026-11-26", "not-a-guid"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(""));

        verifyNoInteractions(planningRepository);
    }

    // ---- POST /api/workshopplanning/{planningDate}/jobs

    @Test
    void planMaintenanceJob_ValidCommand_Returns201WithTheLocationAndThePlanning() throws Exception {
        when(planMaintenanceJobCommandHandler.handleCommand(eq(DATE), any())).thenReturn(planningWithTwoJobs());

        mockMvc.perform(post("/api/workshopplanning/{planningDate}/jobs", "2026-11-26")
                        .contentType(MediaType.APPLICATION_JSON).content(PLAN_MAINTENANCE_JOB_JSON))
                .andExpect(status().isCreated())
                // Known issue (Q38): the type name of the route value instead of the date.
                .andExpect(header().string("Location", "http://localhost/api/workshopplanning/"
                        + "nl.pitstop.workshopmanagementapi.domain.valueobjects.WorkshopPlanningId"))
                .andExpect(jsonPath("$.date").value("2026-11-26T00:00:00"))
                .andExpect(jsonPath("$.jobs.length()").value(2));

        ArgumentCaptor<PlanMaintenanceJob> command = ArgumentCaptor.forClass(PlanMaintenanceJob.class);
        verify(planMaintenanceJobCommandHandler).handleCommand(eq(DATE), command.capture());
        assertThat(command.getValue().jobId()).isEqualTo(JOB_ID);
        assertThat(command.getValue().customerInfo().id()).isEqualTo("3f8a1c2e9b7d4e6fa0c5d3b2e1f4a6c7");
        assertThat(command.getValue().vehicleInfo().licenseNumber()).isEqualTo("AB-123-C");
    }

    @Test
    void planMaintenanceJob_BusinessRuleViolation_Returns409WithTheErrorMessage() throws Exception {
        when(planMaintenanceJobCommandHandler.handleCommand(any(), any())).thenThrow(
                new BusinessRuleViolationException("Only 1 maintenance job can be executed on a vehicle during a certain time-slot."));

        mockMvc.perform(post("/api/workshopplanning/{planningDate}/jobs", "2026-11-26")
                        .contentType(MediaType.APPLICATION_JSON).content(PLAN_MAINTENANCE_JOB_JSON))
                .andExpect(status().isConflict())
                .andExpect(content().json("""
                        {"errorMessage": "Only 1 maintenance job can be executed on a vehicle during a certain time-slot."}
                        """, JsonCompareMode.STRICT));
    }

    @Test
    void planMaintenanceJob_ConcurrencyConflict_Returns500WithoutBody() throws Exception {
        when(planMaintenanceJobCommandHandler.handleCommand(any(), any())).thenThrow(new ConcurrencyException());

        mockMvc.perform(post("/api/workshopplanning/{planningDate}/jobs", "2026-11-26")
                        .contentType(MediaType.APPLICATION_JSON).content(PLAN_MAINTENANCE_JOB_JSON))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(""));
    }

    @Test
    void planMaintenanceJob_InvalidValue_IsNotHandled() {
        // An InvalidValueException (start-time after end-time) is not caught → 500.
        when(planMaintenanceJobCommandHandler.handleCommand(any(), any())).thenThrow(
                new InvalidValueException("The specified start-time may not be after the specified end-time."));

        assertThatThrownBy(() -> mockMvc.perform(post("/api/workshopplanning/{planningDate}/jobs", "2026-11-26")
                .contentType(MediaType.APPLICATION_JSON).content(PLAN_MAINTENANCE_JOB_JSON)))
                .hasRootCauseInstanceOf(InvalidValueException.class);
    }

    @Test
    void planMaintenanceJob_InvalidDate_Returns400() throws Exception {
        mockMvc.perform(post("/api/workshopplanning/{planningDate}/jobs", "26-11-2026")
                        .contentType(MediaType.APPLICATION_JSON).content(PLAN_MAINTENANCE_JOB_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(""));

        verifyNoInteractions(planMaintenanceJobCommandHandler);
    }

    @Test
    void planMaintenanceJob_EmptyBody_Returns400() throws Exception {
        assertPlanBadRequest("");
    }

    @Test
    void planMaintenanceJob_NullBody_Returns400() throws Exception {
        assertPlanBadRequest("null");
    }

    @Test
    void planMaintenanceJob_MalformedJson_Returns400() throws Exception {
        assertPlanBadRequest("{ \"jobId\": ");
    }

    @Test
    void planMaintenanceJob_NonGuidJobId_Returns400() throws Exception {
        assertPlanBadRequest(PLAN_MAINTENANCE_JOB_JSON.replace("0b6f1a5e-7c2d-4e8f-9a3b-5d4c6e7f8a9b", "x"));
    }

    // ---- PUT /api/workshopplanning/{planningDate}/jobs/{jobId}/finish

    @Test
    void finishMaintenanceJob_ExistingJob_Returns200WithoutBody() throws Exception {
        when(finishMaintenanceJobCommandHandler.handleCommand(eq(DATE), any())).thenReturn(planningWithTwoJobs());

        mockMvc.perform(put("/api/workshopplanning/{planningDate}/jobs/{jobId}/finish", "2026-11-26", JOB_ID)
                        .contentType(MediaType.APPLICATION_JSON).content(FINISH_MAINTENANCE_JOB_JSON))
                .andExpect(status().isOk())
                .andExpect(content().string(""));
    }

    @Test
    void finishMaintenanceJob_UnknownPlanning_Returns404() throws Exception {
        mockMvc.perform(put("/api/workshopplanning/{planningDate}/jobs/{jobId}/finish", "2026-11-26", JOB_ID)
                        .contentType(MediaType.APPLICATION_JSON).content(FINISH_MAINTENANCE_JOB_JSON))
                .andExpect(status().isNotFound())
                .andExpect(content().string(""));
    }

    @Test
    void finishMaintenanceJob_UnknownJob_IsNotHandled() {
        // Known issue (Q2): the MaintenanceJobNotFoundException is not mapped to 404 → 500.
        when(finishMaintenanceJobCommandHandler.handleCommand(any(), any())).thenThrow(
                new MaintenanceJobNotFoundException("Maintenance job with id " + JOB_ID + " found."));

        assertThatThrownBy(() -> mockMvc.perform(
                put("/api/workshopplanning/{planningDate}/jobs/{jobId}/finish", "2026-11-26", JOB_ID)
                        .contentType(MediaType.APPLICATION_JSON).content(FINISH_MAINTENANCE_JOB_JSON)))
                .hasRootCauseInstanceOf(MaintenanceJobNotFoundException.class);
    }

    @Test
    void finishMaintenanceJob_AlreadyFinished_IsNotHandled() {
        // Known issue (Q2): unlike the plan action, the finish action does not map the business rule to 409.
        when(finishMaintenanceJobCommandHandler.handleCommand(any(), any())).thenThrow(
                new BusinessRuleViolationException("An already finished job can not be finished."));

        assertThatThrownBy(() -> mockMvc.perform(
                put("/api/workshopplanning/{planningDate}/jobs/{jobId}/finish", "2026-11-26", JOB_ID)
                        .contentType(MediaType.APPLICATION_JSON).content(FINISH_MAINTENANCE_JOB_JSON)))
                .hasRootCauseInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void finishMaintenanceJob_ConcurrencyConflict_Returns500WithoutBody() throws Exception {
        when(finishMaintenanceJobCommandHandler.handleCommand(any(), any())).thenThrow(new ConcurrencyException());

        mockMvc.perform(put("/api/workshopplanning/{planningDate}/jobs/{jobId}/finish", "2026-11-26", JOB_ID)
                        .contentType(MediaType.APPLICATION_JSON).content(FINISH_MAINTENANCE_JOB_JSON))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(""));
    }

    @Test
    void finishMaintenanceJob_RouteJobIdDiffersFromBody_FinishesTheJobOfTheBody() throws Exception {
        // Known issue (Q23).
        when(finishMaintenanceJobCommandHandler.handleCommand(eq(DATE), any())).thenReturn(planningWithTwoJobs());

        mockMvc.perform(put("/api/workshopplanning/{planningDate}/jobs/{jobId}/finish", "2026-11-26", UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON).content(FINISH_MAINTENANCE_JOB_JSON))
                .andExpect(status().isOk());

        ArgumentCaptor<FinishMaintenanceJob> command = ArgumentCaptor.forClass(FinishMaintenanceJob.class);
        verify(finishMaintenanceJobCommandHandler).handleCommand(eq(DATE), command.capture());
        assertThat(command.getValue().jobId()).isEqualTo(JOB_ID);
    }

    @Test
    void finishMaintenanceJob_InvalidRouteJobId_Returns400() throws Exception {
        mockMvc.perform(put("/api/workshopplanning/{planningDate}/jobs/{jobId}/finish", "2026-11-26", "not-a-guid")
                        .contentType(MediaType.APPLICATION_JSON).content(FINISH_MAINTENANCE_JOB_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(""));

        verifyNoInteractions(finishMaintenanceJobCommandHandler);
    }

    @Test
    void finishMaintenanceJob_InvalidDate_Returns400() throws Exception {
        mockMvc.perform(put("/api/workshopplanning/{planningDate}/jobs/{jobId}/finish", "notadate", JOB_ID)
                        .contentType(MediaType.APPLICATION_JSON).content(FINISH_MAINTENANCE_JOB_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(""));

        verifyNoInteractions(finishMaintenanceJobCommandHandler);
    }

    @Test
    void finishMaintenanceJob_EmptyBody_Returns400() throws Exception {
        mockMvc.perform(put("/api/workshopplanning/{planningDate}/jobs/{jobId}/finish", "2026-11-26", JOB_ID)
                        .contentType(MediaType.APPLICATION_JSON).content(""))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(""));

        verifyNoInteractions(finishMaintenanceJobCommandHandler);
    }

    // ---- route date parsing

    @Test
    void parsePlanningDate_AcceptsIsoDatesAndDateTimes_RejectsOtherValues() {
        assertThat(WorkshopPlanningController.parsePlanningDate("2026-11-26")).isEqualTo(DATE);
        assertThat(WorkshopPlanningController.parsePlanningDate("2026-11-26T10:00")).isEqualTo(DATE);
        assertThat(WorkshopPlanningController.parsePlanningDate("2026-11-26T10:00:30.5")).isEqualTo(DATE);
        assertThat(WorkshopPlanningController.parsePlanningDate("2026-02-30")).isNull();
        assertThat(WorkshopPlanningController.parsePlanningDate("26-11-2026")).isNull();
        assertThat(WorkshopPlanningController.parsePlanningDate("notadate")).isNull();
    }

    private void assertPlanBadRequest(String body) throws Exception {
        mockMvc.perform(post("/api/workshopplanning/{planningDate}/jobs", "2026-11-26")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(""));

        verify(planMaintenanceJobCommandHandler, never()).handleCommand(any(), any());
        verify(planningRepository, never()).getById(anyString());
    }

    /** The planning of 2026-11-26 with a planned job (JOB_ID) and a finished job (FINISHED_JOB_ID). */
    private static WorkshopPlanning planningWithTwoJobs() {
        CustomerInfo customer = new CustomerInfo("3f8a1c2e9b7d4e6fa0c5d3b2e1f4a6c7", "Jan Jansen", "+31612345678");
        VehicleInfo vehicle = new VehicleInfo("AB-123-C", "Volkswagen", "Golf");
        LocalDateTime day = DATE.atStartOfDay();
        return new WorkshopPlanning(DATE, List.of(
                new WorkshopPlanningCreated(UUID.randomUUID(), day),
                new MaintenanceJobPlanned(UUID.randomUUID(), JOB_ID, day.plusHours(8), day.plusHours(11), customer,
                        vehicle, "Replace front brake pads"),
                new MaintenanceJobPlanned(UUID.randomUUID(), FINISHED_JOB_ID, day.plusHours(12), day.plusHours(13),
                        customer, new VehicleInfo("12-AB-34", "Opel", "Astra"), "APK"),
                new MaintenanceJobFinished(UUID.randomUUID(), FINISHED_JOB_ID, day.plusHours(12).plusMinutes(15),
                        day.plusHours(13).plusMinutes(30), "Done.")));
    }
}
