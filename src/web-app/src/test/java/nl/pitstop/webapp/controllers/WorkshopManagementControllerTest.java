package nl.pitstop.webapp.controllers;

import static nl.pitstop.webapp.testutils.FixedClockConfiguration.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

import nl.pitstop.webapp.commands.FinishMaintenanceJob;
import nl.pitstop.webapp.commands.PlanMaintenanceJob;
import nl.pitstop.webapp.restclients.WorkshopManagementApi;
import nl.pitstop.webapp.testutils.FixedClockConfiguration;
import nl.pitstop.webapp.testutils.TestData;
import nl.pitstop.webapp.viewmodels.SelectListItem;
import nl.pitstop.webapp.viewmodels.WorkshopManagementDetailsViewModel;
import nl.pitstop.webapp.viewmodels.WorkshopManagementFinishViewModel;
import nl.pitstop.webapp.viewmodels.WorkshopManagementNewViewModel;
import nl.pitstop.webapp.viewmodels.WorkshopManagementViewModel;

/** Today is 2026-11-26 ({@link FixedClockConfiguration}). */
@WebMvcTest(WorkshopManagementController.class)
@Import(FixedClockConfiguration.class)
class WorkshopManagementControllerTest {

    private static final String DATE = "2026-11-26";
    private static final String JOB_ID = TestData.PLANNED_JOB_ID.toString();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private WorkshopManagementApi workshopManagementApi;

    // --- Index: the planning of a day ------------------------------------------------------------------------

    @Test
    void index_WithoutDate_ShowsTodayWithTheJobsOrderedByStartTime() throws Exception {
        when(workshopManagementApi.getWorkshopPlanning(DATE)).thenReturn(
                TestData.planning(TODAY, TestData.plannedJob(TODAY), TestData.completedJob(TODAY)));

        MvcResult result = mockMvc.perform(get("/workshopmanagement"))
                .andExpect(status().isOk())
                .andExpect(view().name("workshopmanagement/index"))
                .andReturn();

        var model = (WorkshopManagementViewModel) model(result);
        assertThat(model.date()).isEqualTo(TODAY.atStartOfDay());
        // 08:00 (completed) before 13:00 (planned)
        assertThat(model.maintenanceJobs()).extracting("id")
                .containsExactly(TestData.COMPLETED_JOB_ID, TestData.PLANNED_JOB_ID);
        assertThat(result.getResponse().getContentAsString()).contains(
                "<b>26-11-2026</b>",
                "href=\"/workshopmanagement?planningDate=2026-11-25\"",      // <
                "href=\"/workshopmanagement?planningDate=2026-11-27\"",      // >
                "href=\"/workshopmanagement?planningDate=2026-11-26\">Today</a>",
                "<tr class=\"clickable completedjob\"",
                "<td>Volkswagen Golf [AB-123-C]</td>",
                "id=\"RegisterMaintenanceJobButton\"");
    }

    @Test
    void index_OtherDay_NoPlanning_ShowsAnEmptyDay() throws Exception {
        // 404 → null in the client: no jobs, not the Offline view.
        when(workshopManagementApi.getWorkshopPlanning("2026-12-01")).thenReturn(null);

        MvcResult result = mockMvc.perform(get("/workshopmanagement").param("planningDate", "2026-12-01"))
                .andExpect(view().name("workshopmanagement/index"))
                .andReturn();

        var model = (WorkshopManagementViewModel) model(result);
        assertThat(model.date()).isEqualTo(LocalDate.of(2026, 12, 1).atStartOfDay());
        assertThat(model.maintenanceJobs()).isEmpty();
        // "Today" still links to today, and a future day can be planned.
        assertThat(result.getResponse().getContentAsString())
                .contains("href=\"/workshopmanagement?planningDate=2026-11-26\"", "id=\"RegisterMaintenanceJobButton\"");
    }

    @Test
    void index_PastDay_HasNoScheduleButton() throws Exception {
        String html = mockMvc.perform(get("/workshopmanagement").param("planningDate", "2026-11-25"))
                .andExpect(view().name("workshopmanagement/index"))
                .andReturn().getResponse().getContentAsString();

        assertThat(html).doesNotContain("RegisterMaintenanceJobButton");
    }

    @Test
    void index_UnreadableDate_ShowsToday() throws Exception {
        // An unreadable date becomes null, and null means today.
        mockMvc.perform(get("/workshopmanagement").param("planningDate", "xyz"))
                .andExpect(view().name("workshopmanagement/index"));

        verify(workshopManagementApi).getWorkshopPlanning(DATE);
    }

    @Test
    void index_ApiUnreachable_RetriesFiveTimesThenShowsTheOfflineView() throws Exception {
        when(workshopManagementApi.getWorkshopPlanning(anyString()))
                .thenThrow(new ResourceAccessException("Connection refused"));

        mockMvc.perform(get("/workshopmanagement"))
                .andExpect(status().isOk())
                .andExpect(view().name("workshopmanagement/offline"));

        verify(workshopManagementApi, times(6)).getWorkshopPlanning(DATE);
    }

    // --- Details ---------------------------------------------------------------------------------------------

    @Test
    void details_ShowsTheJob() throws Exception {
        when(workshopManagementApi.getMaintenanceJob(DATE, JOB_ID)).thenReturn(TestData.plannedJob(TODAY));

        MvcResult result = mockMvc.perform(get("/workshopmanagement/details")
                        .param("planningDate", DATE).param("jobId", JOB_ID))
                .andExpect(view().name("workshopmanagement/details"))
                .andReturn();

        var model = (WorkshopManagementDetailsViewModel) model(result);
        assertThat(model.date()).isEqualTo(TODAY.atStartOfDay());
        assertThat(model.maintenanceJob().getStatus()).isEqualTo("Planned");
        assertThat(result.getResponse().getContentAsString()).contains(
                "href=\"/workshopmanagement/finish?planningDate=2026-11-26&amp;jobId=" + JOB_ID + "\"",
                "href=\"/vehiclemanagement/details?licenseNumber=AB-123-C\"");
    }

    @Test
    void details_UnreadableDate_LooksUpDayOne() throws Exception {
        // An unreadable date becomes 0001-01-01 for this action.
        when(workshopManagementApi.getMaintenanceJob("0001-01-01", JOB_ID)).thenReturn(TestData.plannedJob(TODAY));

        mockMvc.perform(get("/workshopmanagement/details").param("planningDate", "x").param("jobId", JOB_ID))
                .andExpect(view().name("workshopmanagement/details"));

        verify(workshopManagementApi).getMaintenanceJob("0001-01-01", JOB_ID);
    }

    // --- New + RegisterMaintenanceJob ------------------------------------------------------------------------

    @Test
    void newMaintenanceJob_ProposesEightToTenAndListsTheVehicles() throws Exception {
        when(workshopManagementApi.getVehicles()).thenReturn(List.of(TestData.vehicle()));

        MvcResult result = mockMvc.perform(get("/workshopmanagement/new").param("planningDate", DATE))
                .andExpect(view().name("workshopmanagement/new"))
                .andReturn();

        var model = (WorkshopManagementNewViewModel) model(result);
        assertThat(model.getDate()).isEqualTo(TODAY.atStartOfDay());
        assertThat(model.getStartTime()).isEqualTo(LocalTime.of(8, 0));
        assertThat(model.getEndTime()).isEqualTo(LocalTime.of(10, 0));
        assertThat(model.getVehicles()).containsExactly(new SelectListItem("AB-123-C", "Volkswagen Golf [AB-123-C]"));
        assertThat(result.getResponse().getContentAsString()).contains(
                "id=\"StartTime\" name=\"StartTime\" value=\"08:00\"",
                "id=\"EndTime\" name=\"EndTime\" value=\"10:00\"",
                // the hidden date in the general format MM/dd/yyyy HH:mm:ss
                "id=\"Date\" name=\"Date\" value=\"11/26/2026 00:00:00\"");
    }

    @Test
    void registerMaintenanceJob_ValidForm_PlansTheJobForTheOwnerOfTheVehicleAndShowsTheDay() throws Exception {
        givenRefdata();

        mockMvc.perform(validJobForm())
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/workshopmanagement?planningDate=2026-11-26"));

        // The owner comes from the refdata vehicle, which has its ownerId (the known issue of the missing
        // owner id only affects the planning DTO).
        verify(workshopManagementApi).getCustomerById(TestData.CUSTOMER_ID);
        ArgumentCaptor<PlanMaintenanceJob> command = ArgumentCaptor.forClass(PlanMaintenanceJob.class);
        verify(workshopManagementApi).planMaintenanceJob(eq(DATE), command.capture());
        PlanMaintenanceJob cmd = command.getValue();
        assertThat(cmd.messageId()).isNotNull();
        assertThat(cmd.jobId()).isNotNull();
        assertThat(cmd.messageType()).isEqualTo("PlanMaintenanceJob");
        // date + time of day of the posted times
        assertThat(cmd.startTime()).isEqualTo(LocalDateTime.of(2026, 11, 26, 8, 0));
        assertThat(cmd.endTime()).isEqualTo(LocalDateTime.of(2026, 11, 26, 12, 0));
        assertThat(cmd.customerInfo()).isEqualTo(
                new PlanMaintenanceJob.CustomerInfo(TestData.CUSTOMER_ID, "Jan Jansen", "+31612345678"));
        assertThat(cmd.vehicleInfo()).isEqualTo(new PlanMaintenanceJob.VehicleInfo("AB-123-C", "Volkswagen", "Golf"));
        assertThat(cmd.description()).isEqualTo("Brakes");
    }

    @Test
    void registerMaintenanceJob_BusinessRuleViolation_ShowsTheApiMessageOnTheNewView_WithoutRetry()
            throws Exception {
        givenRefdata();
        doThrow(HttpClientErrorException.create(HttpStatus.CONFLICT, "Conflict", null,
                "{\"errorMessage\":\"Maintenancejob overlaps with more than 3 other jobs.\"}".getBytes(), null))
                .when(workshopManagementApi).planMaintenanceJob(eq(DATE), any());

        MvcResult result = mockMvc.perform(validJobForm())
                .andExpect(status().isOk())
                .andExpect(view().name("workshopmanagement/new"))
                .andReturn();

        var model = (WorkshopManagementNewViewModel) model(result);
        assertThat(model.getError()).isEqualTo("Maintenancejob overlaps with more than 3 other jobs.");
        assertThat(model.getVehicles()).hasSize(1);   // repopulated
        assertThat(result.getResponse().getContentAsString()).contains(
                "<label>Unable to register: Maintenancejob overlaps with more than 3 other jobs.</label>",
                "value=\"08:00\"", "value=\"12:00\"", "value=\"Brakes\"",
                // (Thymeleaf writes the boolean attribute last)
                "<option value=\"AB-123-C\" selected=\"selected\">");
        // The 409 is handled inside the action, so the helper does not retry.
        verify(workshopManagementApi, times(1)).planMaintenanceJob(eq(DATE), any());
    }

    @Test
    void registerMaintenanceJob_OtherErrorStatus_IsIgnoredAndTheDayIsShown() throws Exception {
        // Known issue: every error status is caught, and only the 409 is handled.
        givenRefdata();
        doThrow(HttpServerErrorException.create(HttpStatus.INTERNAL_SERVER_ERROR, "Internal Server Error", null,
                null, null)).when(workshopManagementApi).planMaintenanceJob(eq(DATE), any());

        mockMvc.perform(validJobForm())
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/workshopmanagement?planningDate=2026-11-26"));

        verify(workshopManagementApi, times(1)).planMaintenanceJob(eq(DATE), any());
    }

    @Test
    void registerMaintenanceJob_UnknownVehicle_RetriesFiveTimesThenShowsTheOfflineView() throws Exception {
        // 404 → null vehicle → NullPointerException (not an API error status) → resiliency helper.
        when(workshopManagementApi.getVehicleByLicenseNumber("AB-123-C")).thenReturn(null);

        mockMvc.perform(validJobForm())
                .andExpect(view().name("workshopmanagement/offline"));

        verify(workshopManagementApi, times(6)).getVehicleByLicenseNumber("AB-123-C");
        verify(workshopManagementApi, never()).planMaintenanceJob(anyString(), any());
    }

    @Test
    void registerMaintenanceJob_ApiUnreachable_ShowsTheOfflineView() throws Exception {
        givenRefdata();
        doThrow(new ResourceAccessException("Connection refused"))
                .when(workshopManagementApi).planMaintenanceJob(eq(DATE), any());

        mockMvc.perform(validJobForm())
                .andExpect(view().name("workshopmanagement/offline"));

        verify(workshopManagementApi, times(6)).planMaintenanceJob(eq(DATE), any());
    }

    @Test
    void registerMaintenanceJob_InvalidForm_ShowsTheFormAgainWithTheVehicles() throws Exception {
        when(workshopManagementApi.getVehicles()).thenReturn(List.of(TestData.vehicle()));

        MvcResult result = mockMvc.perform(post("/workshopmanagement/registermaintenancejob")
                        .param("StartTime", "abc").param("EndTime", "").param("Description", "")
                        .param("Date", "11/26/2026 00:00:00"))
                .andExpect(status().isOk())
                .andExpect(view().name("workshopmanagement/new"))
                .andReturn();

        // The binding messages for the unreadable values.
        assertThat(result.getResponse().getContentAsString()).contains(
                ">The value &#39;abc&#39; is not valid for Start Time.</span>",
                ">The value &#39;&#39; is invalid.</span>",
                ">The Description field is required.</span>",
                ">Vehicle is required</span>",
                "id=\"StartTime\" name=\"StartTime\" value=\"abc\"");
        assertThat(((WorkshopManagementNewViewModel) model(result)).getVehicles()).hasSize(1);
        verify(workshopManagementApi, never()).planMaintenanceJob(anyString(), any());
    }

    @Test
    void registerMaintenanceJob_FieldsNotPosted_KeepTheDefaults() throws Exception {
        // A date-time that is not posted at all keeps its default (0001-01-01 00:00) and is valid, so no
        // StartTime means 00:00 and no Date means 0001-01-01.
        givenRefdata();

        mockMvc.perform(post("/workshopmanagement/registermaintenancejob")
                        .param("EndTime", "10:00").param("Description", "Brakes")
                        .param("SelectedVehicleLicenseNumber", "AB-123-C"))
                .andExpect(redirectedUrl("/workshopmanagement?planningDate=0001-01-01"));

        ArgumentCaptor<PlanMaintenanceJob> command = ArgumentCaptor.forClass(PlanMaintenanceJob.class);
        verify(workshopManagementApi).planMaintenanceJob(eq("0001-01-01"), command.capture());
        assertThat(command.getValue().startTime()).isEqualTo(LocalDateTime.of(1, 1, 1, 0, 0));
        assertThat(command.getValue().endTime()).isEqualTo(LocalDateTime.of(1, 1, 1, 10, 0));
    }

    // --- Finish + FinishMaintenanceJob -----------------------------------------------------------------------

    @Test
    void finish_ProposesThePlannedTimes() throws Exception {
        when(workshopManagementApi.getMaintenanceJob(DATE, JOB_ID)).thenReturn(TestData.plannedJob(TODAY));

        MvcResult result = mockMvc.perform(get("/workshopmanagement/finish")
                        .param("planningDate", DATE).param("jobId", JOB_ID))
                .andExpect(view().name("workshopmanagement/finish"))
                .andReturn();

        var model = (WorkshopManagementFinishViewModel) model(result);
        assertThat(model.getId()).isEqualTo(TestData.PLANNED_JOB_ID);
        assertThat(model.getActualStartTime()).isEqualTo(LocalTime.of(13, 0));
        assertThat(model.getActualEndTime()).isEqualTo(LocalTime.of(15, 0));
        assertThat(result.getResponse().getContentAsString()).contains(
                "id=\"ActualStartTime\" name=\"ActualStartTime\" value=\"13:00\"",
                "id=\"Id\" name=\"Id\" value=\"" + JOB_ID + "\"");
    }

    @Test
    void finish_UnknownJob_RetriesFiveTimesThenShowsTheOfflineView() throws Exception {
        when(workshopManagementApi.getMaintenanceJob(DATE, JOB_ID)).thenReturn(null);

        mockMvc.perform(get("/workshopmanagement/finish").param("planningDate", DATE).param("jobId", JOB_ID))
                .andExpect(view().name("workshopmanagement/offline"));

        verify(workshopManagementApi, times(6)).getMaintenanceJob(DATE, JOB_ID);
    }

    @Test
    void finishMaintenanceJob_ValidForm_FinishesTheJobAndShowsItsDetails() throws Exception {
        mockMvc.perform(post("/workshopmanagement/finishmaintenancejob")
                        .param("ActualStartTime", "08:00").param("ActualEndTime", "11:00")
                        .param("Notes", "Mechanic notes").param("Date", "11/26/2026 00:00:00").param("Id", JOB_ID))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/workshopmanagement/details?planningDate=2026-11-26&jobId=" + JOB_ID));

        ArgumentCaptor<FinishMaintenanceJob> command = ArgumentCaptor.forClass(FinishMaintenanceJob.class);
        verify(workshopManagementApi).finishMaintenanceJob(eq(DATE), eq(JOB_ID), command.capture());
        assertThat(command.getValue().messageId()).isNotNull();
        assertThat(command.getValue()).extracting("messageType", "jobId", "startTime", "endTime", "notes")
                .containsExactly("FinishMaintenanceJob", TestData.PLANNED_JOB_ID,
                        LocalDateTime.of(2026, 11, 26, 8, 0), LocalDateTime.of(2026, 11, 26, 11, 0),
                        "Mechanic notes");
    }

    @Test
    void finishMaintenanceJob_NoEndTime_PassesValidationThenFails_OfflineView() throws Exception {
        // Known issue: ActualEndTime is not required, but the action needs a value and throws on null.
        mockMvc.perform(post("/workshopmanagement/finishmaintenancejob")
                        .param("ActualStartTime", "08:00").param("ActualEndTime", "")
                        .param("Date", "11/26/2026 00:00:00").param("Id", JOB_ID))
                .andExpect(view().name("workshopmanagement/offline"));

        verify(workshopManagementApi, never()).finishMaintenanceJob(anyString(), anyString(), any());
    }

    @Test
    void finishMaintenanceJob_UnreadableTime_ShowsTheFormAgainWithTheBindingMessage() throws Exception {
        String html = mockMvc.perform(post("/workshopmanagement/finishmaintenancejob")
                        .param("ActualStartTime", "abc").param("ActualEndTime", "11:00")
                        .param("Date", "").param("Id", JOB_ID))
                .andExpect(status().isOk())
                .andExpect(view().name("workshopmanagement/finish"))
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains(">The value &#39;abc&#39; is not valid for Started at.</span>",
                // an empty hidden Date is a binding error, marked with the input-validation-error class
                "<input type=\"hidden\" data-val=\"true\" data-val-required=\"The Date field is required.\" "
                        + "id=\"Date\" name=\"Date\" value=\"\" class=\"input-validation-error\" />");
        verify(workshopManagementApi, never()).finishMaintenanceJob(anyString(), anyString(), any());
    }

    // --- helpers ---------------------------------------------------------------------------------------------

    private void givenRefdata() {
        when(workshopManagementApi.getVehicleByLicenseNumber("AB-123-C")).thenReturn(TestData.vehicle());
        when(workshopManagementApi.getCustomerById(TestData.CUSTOMER_ID)).thenReturn(TestData.customer());
        when(workshopManagementApi.getVehicles()).thenReturn(List.of(TestData.vehicle()));
    }

    private static MockHttpServletRequestBuilder validJobForm() {
        return post("/workshopmanagement/registermaintenancejob")
                .param("StartTime", "08:00").param("EndTime", "12:00").param("Description", "Brakes")
                .param("SelectedVehicleLicenseNumber", "AB-123-C").param("Date", "11/26/2026 00:00:00");
    }

    private static Object model(MvcResult result) {
        return result.getModelAndView().getModel().get("model");
    }
}
