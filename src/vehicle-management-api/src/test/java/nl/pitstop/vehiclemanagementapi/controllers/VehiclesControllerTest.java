package nl.pitstop.vehiclemanagementapi.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;

import jakarta.servlet.ServletException;
import nl.pitstop.infrastructure.messaging.MessagePublisher;
import nl.pitstop.vehiclemanagementapi.dataaccess.VehicleRepository;
import nl.pitstop.vehiclemanagementapi.events.VehicleRegistered;
import nl.pitstop.vehiclemanagementapi.model.Vehicle;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Web-layer tests for {@link VehiclesController}: the routes, status codes, headers and bodies of
 * the controller, with the repository and the publisher mocked (no database, no RabbitMQ).
 */
@WebMvcTest(VehiclesController.class)
class VehiclesControllerTest {

    private static final String LICENSE_NUMBER = "AB-123-C";
    private static final String OWNER_ID = "3f8a1c2e9b7d4e6fa0c5d3b2e1f4a6c7";
    private static final String MESSAGE_ID = "8e0f2a4b-9c1d-4e3f-9a7b-8c9d0e1f2ad7";

    // Same content as contracts/samples/commands/RegisterVehicle.json.
    private static final String REGISTER_VEHICLE_JSON = """
            {
              "messageId": "8e0f2a4b-9c1d-4e3f-9a7b-8c9d0e1f2ad7",
              "messageType": "RegisterVehicle",
              "licenseNumber": "AB-123-C",
              "brand": "Volkswagen",
              "type": "Golf",
              "ownerId": "3f8a1c2e9b7d4e6fa0c5d3b2e1f4a6c7"
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private VehicleRepository vehicleRepository;

    @MockitoBean
    private MessagePublisher messagePublisher;

    @Test
    void getAll_ReturnsAllVehicles() throws Exception {
        when(vehicleRepository.findAll()).thenReturn(List.of(golf(), new Vehicle("1-2-3", "Fiat", null, null)));

        mockMvc.perform(get("/api/vehicles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].licenseNumber").value(LICENSE_NUMBER))
                .andExpect(jsonPath("$[1].brand").value("Fiat"))
                // null values are written as null
                .andExpect(content().string(containsString("\"type\":null")));
    }

    @Test
    void getByLicenseNumber_ExistingVehicle_Returns200WithVehicle() throws Exception {
        when(vehicleRepository.findByLicenseNumber(LICENSE_NUMBER)).thenReturn(Optional.of(golf()));

        mockMvc.perform(get("/api/vehicles/{licenseNumber}", LICENSE_NUMBER))
                .andExpect(status().isOk())
                // Exactly this body: the properties in this order, and the Persistable
                // methods of the entity (id, new) do not leak into the JSON.
                .andExpect(content().string("{\"licenseNumber\":\"AB-123-C\",\"brand\":\"Volkswagen\","
                        + "\"type\":\"Golf\",\"ownerId\":\"3f8a1c2e9b7d4e6fa0c5d3b2e1f4a6c7\"}"));
    }

    @Test
    void getByLicenseNumber_LowercaseLicenseNumber_LooksUpUpperCaseAndReturns200() throws Exception {
        when(vehicleRepository.findByLicenseNumber(LICENSE_NUMBER)).thenReturn(Optional.of(golf()));

        mockMvc.perform(get("/api/vehicles/{licenseNumber}", "ab-123-c"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.licenseNumber").value(LICENSE_NUMBER));

        verify(vehicleRepository).findByLicenseNumber(LICENSE_NUMBER);
    }

    @Test
    void getByLicenseNumber_UnknownVehicle_Returns404() throws Exception {
        when(vehicleRepository.findByLicenseNumber(anyString())).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/vehicles/{licenseNumber}", "unknown"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(""));
    }

    @Test
    void register_ValidCommand_Returns201WithLocationAndPublishesEvent() throws Exception {
        mockMvc.perform(post("/api/vehicles").contentType(MediaType.APPLICATION_JSON).content(REGISTER_VEHICLE_JSON))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/vehicles/" + LICENSE_NUMBER))
                .andExpect(jsonPath("$.licenseNumber").value(LICENSE_NUMBER))
                .andExpect(jsonPath("$.ownerId").value(OWNER_ID));

        ArgumentCaptor<Vehicle> stored = ArgumentCaptor.forClass(Vehicle.class);
        verify(vehicleRepository).saveAndFlush(stored.capture());
        assertThat(stored.getValue().getLicenseNumber()).isEqualTo(LICENSE_NUMBER);
        assertThat(stored.getValue().getOwnerId()).isEqualTo(OWNER_ID);
        assertThat(stored.getValue().isNew()).isTrue();

        ArgumentCaptor<VehicleRegistered> published = ArgumentCaptor.forClass(VehicleRegistered.class);
        verify(messagePublisher).publishMessage(eq("VehicleRegistered"), published.capture(), eq(""));
        assertThat(published.getValue().licenseNumber()).isEqualTo(LICENSE_NUMBER);
        assertThat(published.getValue().brand()).isEqualTo("Volkswagen");
        assertThat(published.getValue().type()).isEqualTo("Golf");
        assertThat(published.getValue().ownerId()).isEqualTo(OWNER_ID);
    }

    @Test
    void register_LowercaseLicenseNumber_StoresPublishesAndReturnsUpperCase() throws Exception {
        mockMvc.perform(post("/api/vehicles").contentType(MediaType.APPLICATION_JSON)
                        .content(REGISTER_VEHICLE_JSON.replace(LICENSE_NUMBER, "ab-123-c")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/vehicles/" + LICENSE_NUMBER))
                .andExpect(jsonPath("$.licenseNumber").value(LICENSE_NUMBER));

        ArgumentCaptor<Vehicle> stored = ArgumentCaptor.forClass(Vehicle.class);
        verify(vehicleRepository).saveAndFlush(stored.capture());
        assertThat(stored.getValue().getLicenseNumber()).isEqualTo(LICENSE_NUMBER);

        ArgumentCaptor<VehicleRegistered> published = ArgumentCaptor.forClass(VehicleRegistered.class);
        verify(messagePublisher).publishMessage(eq("VehicleRegistered"), published.capture(), eq(""));
        assertThat(published.getValue().licenseNumber()).isEqualTo(LICENSE_NUMBER);
    }

    @Test
    void register_InvalidLowercaseLicenseNumber_Returns400WithTheValueAsSent() throws Exception {
        mockMvc.perform(post("/api/vehicles").contentType(MediaType.APPLICATION_JSON)
                        .content(REGISTER_VEHICLE_JSON.replace(LICENSE_NUMBER, "ab-1234-c")))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("The specified license-number 'ab-1234-c' was not in the correct format."));

        verifyNothingSavedOrPublished();
    }

    @Test
    void normalizeLicenseNumber_UpperCasesLettersOnly() {
        assertThat(VehiclesController.normalizeLicenseNumber("ab-1-xi")).isEqualTo("AB-1-XI");
        assertThat(VehiclesController.normalizeLicenseNumber("12-ab-3")).isEqualTo("12-AB-3");
    }

    @Test
    void register_LicenseNumberWithFinalNewline_Returns201WithEncodedLocation() throws Exception {
        // A final "\n" is accepted (known issue) and URL-encoded in the Location header.
        mockMvc.perform(post("/api/vehicles").contentType(MediaType.APPLICATION_JSON)
                        .content(REGISTER_VEHICLE_JSON.replace(LICENSE_NUMBER, "AB-12-CD\\n")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/vehicles/AB-12-CD%0A"));
    }

    @Test
    void register_InvalidLicenseNumber_Returns400WithMessageAndDoesNotSaveOrPublish() throws Exception {
        mockMvc.perform(post("/api/vehicles").contentType(MediaType.APPLICATION_JSON)
                        .content(REGISTER_VEHICLE_JSON.replace(LICENSE_NUMBER, "AB-1234-C")))
                .andExpect(status().isBadRequest())
                // No Accept header: text/plain with the bare text
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
                .andExpect(content().string("The specified license-number 'AB-1234-C' was not in the correct format."));

        verifyNothingSavedOrPublished();
    }

    @Test
    void register_LicenseNumberWithFinalCarriageReturn_Returns400() throws Exception {
        mockMvc.perform(post("/api/vehicles").contentType(MediaType.APPLICATION_JSON)
                        .content(REGISTER_VEHICLE_JSON.replace(LICENSE_NUMBER, "AB-12-CD\\r")))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("The specified license-number 'AB-12-CD\r' was not in the correct format."));

        verifyNothingSavedOrPublished();
    }

    @Test
    void register_MissingLicenseNumber_FailsWithUnhandledException() {
        // The null license number makes the check throw, which is not caught: 500.
        // MockMvc has no Boot error page, so the unhandled exception surfaces as a ServletException here;
        // in the running service it is Boot's 500.
        assertThatThrownBy(() -> mockMvc.perform(post("/api/vehicles").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"messageId\": \"" + MESSAGE_ID + "\", \"brand\": \"Volkswagen\"}")))
                .isInstanceOf(ServletException.class)
                .hasRootCauseInstanceOf(NullPointerException.class);

        verifyNothingSavedOrPublished();
    }

    @Test
    void register_DatabaseError_Returns500WithoutBodyAndDoesNotPublish() throws Exception {
        when(vehicleRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate key"));

        mockMvc.perform(post("/api/vehicles").contentType(MediaType.APPLICATION_JSON).content(REGISTER_VEHICLE_JSON))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(""));

        verify(messagePublisher, never()).publishMessage(anyString(), any(), anyString());
    }

    @Test
    void register_MalformedJson_Returns400WithoutBody() throws Exception {
        assertBadRequestWithoutBody("{ \"licenseNumber\": ");
    }

    @Test
    void register_EmptyBody_Returns400WithoutBody() throws Exception {
        assertBadRequestWithoutBody("");
    }

    @Test
    void register_NullBody_Returns400WithoutBody() throws Exception {
        assertBadRequestWithoutBody("null");
    }

    @Test
    void register_InvalidMessageId_Returns400WithoutBody() throws Exception {
        assertBadRequestWithoutBody(REGISTER_VEHICLE_JSON.replace(MESSAGE_ID, "not-a-uuid"));
    }

    private void assertBadRequestWithoutBody(String body) throws Exception {
        mockMvc.perform(post("/api/vehicles").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(""));

        verifyNothingSavedOrPublished();
    }

    private void verifyNothingSavedOrPublished() {
        verify(vehicleRepository, never()).saveAndFlush(any());
        verify(messagePublisher, never()).publishMessage(anyString(), any(), anyString());
    }

    private static Vehicle golf() {
        return new Vehicle(LICENSE_NUMBER, "Volkswagen", "Golf", OWNER_ID);
    }
}
