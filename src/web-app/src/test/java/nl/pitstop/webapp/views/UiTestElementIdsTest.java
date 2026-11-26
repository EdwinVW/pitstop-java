package nl.pitstop.webapp.views;

import static nl.pitstop.webapp.testutils.FixedClockConfiguration.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.HttpClientErrorException;

import nl.pitstop.webapp.models.Vehicle;
import nl.pitstop.webapp.restclients.CustomerManagementApi;
import nl.pitstop.webapp.restclients.VehicleManagementApi;
import nl.pitstop.webapp.restclients.WorkshopManagementApi;
import nl.pitstop.webapp.testutils.FixedClockConfiguration;
import nl.pitstop.webapp.testutils.TestData;

/**
 * Renders every page the UI test ({@code ui-test/}) visits and checks that the elements its page
 * objects use are there: the {@code #PageTitle} texts, the {@code #MainMenu.*} links, the buttons, the form
 * field names and the {@code #JobStatus} / {@code .alert-danger label} elements. The selectors are those of
 * the page objects in {@code ui-test} ({@code nl.pitstop.uitest.pagemodel}); the test ensures that all referenced elements exist on the rendered pages.
 */
@WebMvcTest
@Import(FixedClockConfiguration.class)
class UiTestElementIdsTest {

    private static final String DATE = "2026-11-26";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CustomerManagementApi customerManagementApi;

    @MockitoBean
    private VehicleManagementApi vehicleManagementApi;

    @MockitoBean
    private WorkshopManagementApi workshopManagementApi;

    @Test
    void homePage() throws Exception {
        String html = render("/");

        assertPageTitle(html, "Pitstop - Garage Management System");
        assertMainMenu(html);
    }

    @Test
    void aboutPage() throws Exception {
        String html = render("/home/about");

        assertPageTitle(html, "About Pitstop");
        assertMainMenu(html);
    }

    @Test
    void customerPages() throws Exception {
        when(customerManagementApi.getCustomers()).thenReturn(List.of(TestData.customer()));
        when(customerManagementApi.getCustomerById(TestData.CUSTOMER_ID)).thenReturn(TestData.customer());

        String overview = render("/customermanagement");
        assertPageTitle(overview, "Customer Management - overview");
        assertMainMenu(overview);
        assertThat(overview).contains("id=\"RegisterCustomerButton\"", "<td>Jan Jansen</td>");

        String register = render("/customermanagement/new");
        assertPageTitle(register, "Customer Management - register customer");
        assertThat(register).contains("name=\"Customer.Name\"", "name=\"Customer.Address\"",
                "name=\"Customer.PostalCode\"", "name=\"Customer.City\"", "name=\"Customer.TelephoneNumber\"",
                "name=\"Customer.EmailAddress\"", "id=\"SubmitButton\"", "id=\"CancelButton\"");

        String details = render("/customermanagement/details/" + TestData.CUSTOMER_ID);
        assertPageTitle(details, "Customer Management - details");
        assertThat(details).contains("id=\"BackButton\"");
    }

    @Test
    void vehiclePages() throws Exception {
        when(vehicleManagementApi.getVehicles()).thenReturn(List.of(TestData.vehicle()));
        when(vehicleManagementApi.getVehicleByLicenseNumber(TestData.LICENSE_NUMBER)).thenReturn(TestData.vehicle());
        when(customerManagementApi.getCustomers()).thenReturn(List.of(TestData.customer()));
        when(customerManagementApi.getCustomerById(TestData.CUSTOMER_ID)).thenReturn(TestData.customer());

        String overview = render("/vehiclemanagement");
        assertPageTitle(overview, "Vehicle Management - overview");
        assertThat(overview).contains("id=\"RegisterVehicleButton\"", "<td>AB-123-C</td>");

        String register = render("/vehiclemanagement/new");
        assertPageTitle(register, "Vehicle Management - register vehicle");
        // The UI test selects the owner by its label (the customer name).
        assertThat(register).contains("name=\"Vehicle.LicenseNumber\"", "name=\"Vehicle.Brand\"",
                "name=\"Vehicle.Type\"", "id=\"SelectedCustomerId\"",
                "<option value=\"" + TestData.CUSTOMER_ID + "\">Jan Jansen</option>",
                "id=\"SubmitButton\"", "id=\"CancelButton\"");
        // The client-side pattern is the server-side one.
        assertThat(register).contains("data-val-regex-pattern=\"" + Vehicle.LICENSE_NUMBER_PATTERN + "\"");

        String details = render("/vehiclemanagement/details?licenseNumber=" + TestData.LICENSE_NUMBER);
        assertPageTitle(details, "Vehicle Management - details");
        assertThat(details).contains("id=\"BackButton\"");
    }

    @Test
    void workshopPages() throws Exception {
        when(workshopManagementApi.getWorkshopPlanning(DATE))
                .thenReturn(TestData.planning(TODAY, TestData.plannedJob(TODAY)));
        when(workshopManagementApi.getMaintenanceJob(DATE, TestData.PLANNED_JOB_ID.toString()))
                .thenReturn(TestData.plannedJob(TODAY));
        when(workshopManagementApi.getMaintenanceJob(DATE, TestData.COMPLETED_JOB_ID.toString()))
                .thenReturn(TestData.completedJob(TODAY));
        when(workshopManagementApi.getVehicles()).thenReturn(List.of(TestData.vehicle()));

        String overview = render("/workshopmanagement");
        assertPageTitle(overview, "Workshop Management - overview");
        assertThat(overview).contains("id=\"RegisterMaintenanceJobButton\"", "<td>Replace front brake pads</td>");

        String register = render("/workshopmanagement/new?planningDate=" + DATE);
        assertPageTitle(register, "Workshop Management - schedule maintenance");
        // The UI test selects the vehicle by its value (the license number).
        assertThat(register).contains("name=\"StartTime\"", "name=\"EndTime\"", "name=\"Description\"",
                "id=\"SelectedVehicleLicenseNumber\"", "<option value=\"AB-123-C\">", "id=\"SubmitButton\"",
                "id=\"CancelButton\"");

        String plannedDetails = render(
                "/workshopmanagement/details?planningDate=" + DATE + "&jobId=" + TestData.PLANNED_JOB_ID);
        assertPageTitle(plannedDetails, "Workshop Management - details");
        assertThat(plannedDetails).contains("<td id=\"JobStatus\"><b>Planned</b></td>", "id=\"CompleteButton\"",
                "id=\"BackButton\"");

        String completedDetails = render(
                "/workshopmanagement/details?planningDate=" + DATE + "&jobId=" + TestData.COMPLETED_JOB_ID);
        assertThat(completedDetails).contains("<td id=\"JobStatus\"><b>Completed</b></td>")
                .doesNotContain("id=\"CompleteButton\"");

        String finish = render(
                "/workshopmanagement/finish?planningDate=" + DATE + "&jobId=" + TestData.PLANNED_JOB_ID);
        assertPageTitle(finish, "Workshop Management - finish maintenance job");
        // The cancel link of this page is "BackButton", which the UI test's page object clicks, so pin it here.
        assertThat(finish).contains("name=\"ActualStartTime\"", "name=\"ActualEndTime\"", "name=\"Notes\"",
                "id=\"CompleteButton\"", "id=\"BackButton\"");
    }

    @Test
    void registerMaintenanceJobPage_BusinessRuleViolation_ShowsAlertDangerLabel() throws Exception {
        when(workshopManagementApi.getVehicleByLicenseNumber(TestData.LICENSE_NUMBER)).thenReturn(TestData.vehicle());
        when(workshopManagementApi.getCustomerById(TestData.CUSTOMER_ID)).thenReturn(TestData.customer());
        when(workshopManagementApi.getVehicles()).thenReturn(List.of(TestData.vehicle()));
        org.mockito.Mockito.doThrow(HttpClientErrorException.create(HttpStatus.CONFLICT, "Conflict", null,
                        "{\"errorMessage\":\"Not allowed\"}".getBytes(), null))
                .when(workshopManagementApi).planMaintenanceJob(eq(DATE), any());

        String html = mockMvc.perform(post("/workshopmanagement/registermaintenancejob")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("StartTime", "08:00").param("EndTime", "12:00").param("Description", "Brakes")
                        .param("SelectedVehicleLicenseNumber", TestData.LICENSE_NUMBER)
                        .param("Date", "11/26/2026 00:00:00"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertPageTitle(html, "Workshop Management - schedule maintenance");
        assertThat(html).contains("<div class=\"well-sm alert-danger\">",
                "<label>Unable to register: Not allowed</label>");
    }

    @Test
    void offlinePages() throws Exception {
        when(customerManagementApi.getCustomers()).thenThrow(new IllegalStateException("down"));
        when(vehicleManagementApi.getVehicles()).thenThrow(new IllegalStateException("down"));
        when(workshopManagementApi.getWorkshopPlanning(any())).thenThrow(new IllegalStateException("down"));

        assertPageTitle(render("/customermanagement"), "Customer Management - offline");
        assertPageTitle(render("/vehiclemanagement"), "Vehicle Management - offline");
        assertPageTitle(render("/workshopmanagement"), "Workshop Management - offline");
    }

    private String render(String url) throws Exception {
        return mockMvc.perform(get(url))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    /** {@code PitstopPage.IsActiveAsync}: the text of {@code #PageTitle}. */
    private static void assertPageTitle(String html, String title) {
        assertThat(html).contains("<h3 id=\"PageTitle\">" + title + "</h3>");
    }

    /** {@code MainMenu}: {@code #MainMenu\.Home}, ... */
    private static void assertMainMenu(String html) {
        assertThat(html).contains("id=\"MainMenu.Home\"", "id=\"MainMenu.CustomerManagement\"",
                "id=\"MainMenu.VehicleManagement\"", "id=\"MainMenu.WorkshopManagement\"", "id=\"MainMenu.About\"");
    }
}
