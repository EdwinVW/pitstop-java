package nl.pitstop.webapp.configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.LocalDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;

import nl.pitstop.webapp.commands.FinishMaintenanceJob;
import nl.pitstop.webapp.commands.PlanMaintenanceJob;
import nl.pitstop.webapp.commands.RegisterCustomer;
import nl.pitstop.webapp.commands.RegisterVehicle;
import nl.pitstop.webapp.models.MaintenanceJob;
import nl.pitstop.webapp.models.WorkshopPlanning;
import nl.pitstop.webapp.restclients.RestCustomerManagementApi;
import nl.pitstop.webapp.restclients.RestVehicleManagementApi;
import nl.pitstop.webapp.restclients.RestWorkshopManagementApi;

import tools.jackson.databind.json.JsonMapper;

/**
 * The three REST clients against a mocked server: the URLs (base URL {@code http://<host:port>/api} + the
 * lowercase paths of the client interfaces), the JSON in both directions, and the per-call 404 handling of the
 * {@code Rest*Api} classes (only the "get one" calls map a 404 to {@code null}).
 */
class RestClientsTest {

    private static final ApiServiceLocations LOCATIONS =
            new ApiServiceLocations("cm:5100", "vm:5000", "wm:5200");
    private static final String CUSTOMER_ID = "3f8a1c2e9b7d4e6fa0c5d3b2e1f4a6c7";

    private final RestClient.Builder builder =
            new RestClientConfiguration().restClientBuilder(JsonMapper.builder().build());
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

    // --- CustomerManagementAPI -------------------------------------------------------------------------------

    @Test
    void customers_GetAll_And_GetById_ReadTheCamelCaseJson() {
        var api = new RestCustomerManagementApi(LOCATIONS, builder);
        String customer = """
                {"customerId":"%s","name":"Jan Jansen","address":"Hoofdstraat 1","postalCode":"1234 AB",
                 "city":"Amsterdam","telephoneNumber":"+31612345678","emailAddress":"jan@example.com"}"""
                .formatted(CUSTOMER_ID);
        server.expect(requestTo("http://cm:5100/api/customers")).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("[" + customer + "]", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://cm:5100/api/customers/" + CUSTOMER_ID))
                .andRespond(withSuccess(customer, MediaType.APPLICATION_JSON));

        assertThat(api.getCustomers()).singleElement().extracting("name", "city")
                .containsExactly("Jan Jansen", "Amsterdam");
        assertThat(api.getCustomerById(CUSTOMER_ID).getEmailAddress()).isEqualTo("jan@example.com");
        server.verify();
    }

    @Test
    void customers_GetById_404_ReturnsNull_OtherErrorsThrow() {
        var api = new RestCustomerManagementApi(LOCATIONS, builder);
        server.expect(requestTo("http://cm:5100/api/customers/unknown")).andRespond(withResourceNotFound());
        server.expect(requestTo("http://cm:5100/api/customers/broken")).andRespond(withServerError());
        server.expect(requestTo("http://cm:5100/api/customers")).andRespond(withResourceNotFound());

        assertThat(api.getCustomerById("unknown")).isNull();
        assertThatThrownBy(() -> api.getCustomerById("broken")).isInstanceOf(HttpServerErrorException.class);
        // getCustomers has no 404 handling.
        assertThatThrownBy(api::getCustomers).isInstanceOf(HttpClientErrorException.NotFound.class);
        server.verify();
    }

    @Test
    void customers_Register_PostsTheCommandInTheCatalogFormat() {
        var api = new RestCustomerManagementApi(LOCATIONS, builder);
        UUID messageId = UUID.fromString("9f1a3b5c-0d2e-4f4a-8b8c-9d0e1f2a3be5");
        server.expect(requestTo("http://cm:5100/api/customers")).andExpect(method(HttpMethod.POST))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(content().json("""
                        {"messageId":"9f1a3b5c-0d2e-4f4a-8b8c-9d0e1f2a3be5","messageType":"RegisterCustomer",
                         "customerId":"%s","name":"Jan Jansen","address":"Hoofdstraat 1","postalCode":"1234 AB",
                         "city":"Amsterdam","telephoneNumber":"+31612345678","emailAddress":"jan@example.com"}"""
                        .formatted(CUSTOMER_ID), org.springframework.test.json.JsonCompareMode.STRICT))
                .andRespond(withStatus(HttpStatus.CREATED));

        api.registerCustomer(new RegisterCustomer(messageId, CUSTOMER_ID, "Jan Jansen", "Hoofdstraat 1", "1234 AB",
                "Amsterdam", "+31612345678", "jan@example.com"));
        server.verify();
    }

    // --- VehicleManagementAPI --------------------------------------------------------------------------------

    @Test
    void vehicles_GetByLicenseNumber_404_ReturnsNull() {
        var api = new RestVehicleManagementApi(LOCATIONS, builder);
        server.expect(requestTo("http://vm:5000/api/vehicles/AB-123-C"))
                .andRespond(withSuccess("""
                        {"licenseNumber":"AB-123-C","brand":"Volkswagen","type":"Golf","ownerId":"%s"}"""
                        .formatted(CUSTOMER_ID), MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://vm:5000/api/vehicles/ZZ-999-Z")).andRespond(withResourceNotFound());

        assertThat(api.getVehicleByLicenseNumber("AB-123-C").getOwnerId()).isEqualTo(CUSTOMER_ID);
        assertThat(api.getVehicleByLicenseNumber("ZZ-999-Z")).isNull();
        server.verify();
    }

    @Test
    void vehicles_Register_400_Throws() {
        var api = new RestVehicleManagementApi(LOCATIONS, builder);
        server.expect(requestTo("http://vm:5000/api/vehicles")).andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {"messageType":"RegisterVehicle","licenseNumber":"x","brand":"b","type":"t","ownerId":"o"}"""))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).body("The specified license-number 'x' was not in "
                        + "the correct format.").contentType(MediaType.TEXT_PLAIN));

        assertThatThrownBy(() -> api.registerVehicle(new RegisterVehicle(UUID.randomUUID(), "x", "b", "t", "o")))
                .isInstanceOf(HttpClientErrorException.BadRequest.class);
        server.verify();
    }

    // --- WorkshopManagementAPI -------------------------------------------------------------------------------

    @Test
    void workshop_GetPlanning_ReadsTheJobs_IgnoringTheApiStatusAndMissingOwnerId() {
        var api = new RestWorkshopManagementApi(LOCATIONS, builder);
        server.expect(requestTo("http://wm:5200/api/workshopplanning/2026-11-26"))
                .andRespond(withSuccess("""
                        {"date":"2026-11-26T00:00:00","jobs":[{"id":"262fe127-6c45-463a-842c-790f52d9f3b6",
                          "startTime":"2026-11-26T08:00:00","endTime":"2026-11-26T11:00:00",
                          "vehicle":{"licenseNumber":"AB-123-C","brand":"Volkswagen","type":"Golf","ownerId":null},
                          "customer":{"customerId":"%s","name":"Jan Jansen","telephoneNumber":"+31612345678"},
                          "description":"Brakes","actualStartTime":"2026-11-26T08:15:00",
                          "actualEndTime":"2026-11-26T11:30:00","notes":"Done","status":"Completed"}]}"""
                        .formatted(CUSTOMER_ID), MediaType.APPLICATION_JSON));

        WorkshopPlanning planning = api.getWorkshopPlanning("2026-11-26");

        assertThat(planning.getDate()).isEqualTo(LocalDateTime.of(2026, 11, 26, 0, 0));
        MaintenanceJob job = planning.getJobs().getFirst();
        assertThat(job.getActualEndTime()).isEqualTo(LocalDateTime.of(2026, 11, 26, 11, 30));
        assertThat(job.getStatus()).isEqualTo("Completed");          // derived in the WebApp
        assertThat(job.getVehicle().getOwnerId()).isNull();          // known issue Q4 (API side)
        assertThat(job.getCustomer().getName()).isEqualTo("Jan Jansen");
        server.verify();
    }

    @Test
    void workshop_GetOneCalls_404_ReturnNull() {
        var api = new RestWorkshopManagementApi(LOCATIONS, builder);
        server.expect(requestTo("http://wm:5200/api/workshopplanning/2026-12-01")).andRespond(withResourceNotFound());
        server.expect(requestTo("http://wm:5200/api/workshopplanning/2026-11-26/jobs/j1"))
                .andRespond(withResourceNotFound());
        server.expect(requestTo("http://wm:5200/api/refdata/customers/c1")).andRespond(withResourceNotFound());
        server.expect(requestTo("http://wm:5200/api/refdata/vehicles/v1")).andRespond(withResourceNotFound());

        assertThat(api.getWorkshopPlanning("2026-12-01")).isNull();
        assertThat(api.getMaintenanceJob("2026-11-26", "j1")).isNull();
        assertThat(api.getCustomerById("c1")).isNull();
        assertThat(api.getVehicleByLicenseNumber("v1")).isNull();
        server.verify();
    }

    @Test
    void workshop_Refdata_ListsComeFromTheRefdataEndpoints() {
        var api = new RestWorkshopManagementApi(LOCATIONS, builder);
        server.expect(requestTo("http://wm:5200/api/refdata/customers"))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://wm:5200/api/refdata/vehicles"))
                .andRespond(withSuccess("""
                        [{"licenseNumber":"AB-123-C","brand":"Volkswagen","type":"Golf","ownerId":"%s"}]"""
                        .formatted(CUSTOMER_ID), MediaType.APPLICATION_JSON));

        assertThat(api.getCustomers()).isEmpty();
        assertThat(api.getVehicles()).singleElement().extracting("ownerId").isEqualTo(CUSTOMER_ID);
        server.verify();
    }

    @Test
    void workshop_PlanMaintenanceJob_PostsTheNestedInfoObjects_409Throws() {
        var api = new RestWorkshopManagementApi(LOCATIONS, builder);
        server.expect(requestTo("http://wm:5200/api/workshopplanning/2026-11-26/jobs"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {"messageType":"PlanMaintenanceJob","jobId":"0b6f1a5e-7c2d-4e8f-9a3b-5d4c6e7f8a9b",
                         "startTime":"2026-11-26T08:00:00","endTime":"2026-11-26T11:00:00",
                         "customerInfo":{"id":"%s","name":"Jan Jansen","telephoneNumber":"+31612345678"},
                         "vehicleInfo":{"licenseNumber":"AB-123-C","brand":"Volkswagen","type":"Golf"},
                         "description":"Replace front brake pads"}""".formatted(CUSTOMER_ID)))
                .andRespond(withStatus(HttpStatus.CONFLICT).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"errorMessage\":\"Not allowed\"}"));

        var command = new PlanMaintenanceJob(UUID.randomUUID(), UUID.fromString("0b6f1a5e-7c2d-4e8f-9a3b-5d4c6e7f8a9b"),
                LocalDateTime.of(2026, 11, 26, 8, 0), LocalDateTime.of(2026, 11, 26, 11, 0),
                new PlanMaintenanceJob.CustomerInfo(CUSTOMER_ID, "Jan Jansen", "+31612345678"),
                new PlanMaintenanceJob.VehicleInfo("AB-123-C", "Volkswagen", "Golf"), "Replace front brake pads");

        // Not mapped by the client: the controller reads the 409's body.
        assertThatThrownBy(() -> api.planMaintenanceJob("2026-11-26", command))
                .isInstanceOfSatisfying(HttpClientErrorException.Conflict.class,
                        ex -> assertThat(ex.getResponseBodyAsString()).isEqualTo("{\"errorMessage\":\"Not allowed\"}"));
        server.verify();
    }

    @Test
    void workshop_FinishMaintenanceJob_PutsToTheJobsFinishPath() {
        var api = new RestWorkshopManagementApi(LOCATIONS, builder);
        UUID jobId = UUID.fromString("0b6f1a5e-7c2d-4e8f-9a3b-5d4c6e7f8a9b");
        server.expect(requestTo("http://wm:5200/api/workshopplanning/2026-11-26/jobs/" + jobId + "/finish"))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(content().json("""
                        {"messageType":"FinishMaintenanceJob","jobId":"%s","startTime":"2026-11-26T08:00:00",
                         "endTime":"2026-11-26T11:30:00","notes":"Done"}""".formatted(jobId)))
                .andRespond(withSuccess());

        api.finishMaintenanceJob("2026-11-26", jobId.toString(), new FinishMaintenanceJob(UUID.randomUUID(), jobId,
                LocalDateTime.of(2026, 11, 26, 8, 0), LocalDateTime.of(2026, 11, 26, 11, 30), "Done"));
        server.verify();
    }
}
