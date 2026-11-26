package nl.pitstop.webapp.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.HttpClientErrorException;

import nl.pitstop.webapp.commands.RegisterVehicle;
import nl.pitstop.webapp.restclients.CustomerManagementApi;
import nl.pitstop.webapp.restclients.VehicleManagementApi;
import nl.pitstop.webapp.testutils.TestData;
import nl.pitstop.webapp.viewmodels.SelectListItem;
import nl.pitstop.webapp.viewmodels.VehicleManagementDetailsViewModel;
import nl.pitstop.webapp.viewmodels.VehicleManagementNewViewModel;

@WebMvcTest(VehicleManagementController.class)
class VehicleManagementControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private VehicleManagementApi vehicleManagementApi;

    @MockitoBean
    private CustomerManagementApi customerManagementApi;

    @Test
    void index_ShowsTheVehiclesOfTheApi() throws Exception {
        when(vehicleManagementApi.getVehicles()).thenReturn(List.of(TestData.vehicle()));

        String html = mockMvc.perform(get("/vehiclemanagement"))
                .andExpect(status().isOk())
                .andExpect(view().name("vehiclemanagement/index"))
                .andReturn().getResponse().getContentAsString();

        // The license number is passed in the query string, not as a route segment.
        assertThat(html).contains("<td>AB-123-C</td>",
                "location.href = &#39;/vehiclemanagement/details?licenseNumber=AB-123-C&#39;");
    }

    @Test
    void details_ShowsTheVehicleAndTheNameOfItsOwner() throws Exception {
        when(vehicleManagementApi.getVehicleByLicenseNumber(TestData.LICENSE_NUMBER)).thenReturn(TestData.vehicle());
        when(customerManagementApi.getCustomerById(TestData.CUSTOMER_ID)).thenReturn(TestData.customer());

        var result = mockMvc.perform(get("/vehiclemanagement/details").param("licenseNumber", "AB-123-C"))
                .andExpect(status().isOk())
                .andExpect(view().name("vehiclemanagement/details"))
                .andReturn();

        var model = (VehicleManagementDetailsViewModel) result.getModelAndView().getModel().get("model");
        assertThat(model.vehicle().getLicenseNumber()).isEqualTo("AB-123-C");
        assertThat(model.owner()).isEqualTo("Jan Jansen");
        assertThat(result.getResponse().getContentAsString())
                .contains("<a href=\"/customermanagement/details/" + TestData.CUSTOMER_ID + "\">Jan Jansen</a>");
    }

    @Test
    void details_UnknownVehicle_NullFromThe404_RetriesFiveTimesThenShowsTheOfflineView() throws Exception {
        // Known issue: the owner id of the null vehicle fails inside the resiliency helper, so an unknown
        // license number ends in the Offline view.
        when(vehicleManagementApi.getVehicleByLicenseNumber("ZZ-999-Z")).thenReturn(null);

        mockMvc.perform(get("/vehiclemanagement/details").param("licenseNumber", "ZZ-999-Z"))
                .andExpect(status().isOk())
                .andExpect(view().name("vehiclemanagement/offline"));

        verify(vehicleManagementApi, times(6)).getVehicleByLicenseNumber("ZZ-999-Z");
        verifyNoInteractions(customerManagementApi);
    }

    @Test
    void newVehicle_OffersTheCustomersAsOwners() throws Exception {
        when(customerManagementApi.getCustomers()).thenReturn(List.of(TestData.customer()));

        var result = mockMvc.perform(get("/vehiclemanagement/new"))
                .andExpect(status().isOk())
                .andExpect(view().name("vehiclemanagement/new"))
                .andReturn();

        var model = (VehicleManagementNewViewModel) result.getModelAndView().getModel().get("model");
        assertThat(model.getCustomers()).containsExactly(new SelectListItem(TestData.CUSTOMER_ID, "Jan Jansen"));
    }

    @Test
    void newVehicle_CustomerApiUnreachable_ShowsTheVehicleOfflineView() throws Exception {
        when(customerManagementApi.getCustomers()).thenThrow(new IllegalStateException("down"));

        mockMvc.perform(get("/vehiclemanagement/new"))
                .andExpect(status().isOk())
                .andExpect(view().name("vehiclemanagement/offline"));
    }

    @Test
    void register_ValidForm_RegistersTheVehicleForTheSelectedOwnerAndRedirects() throws Exception {
        mockMvc.perform(post("/vehiclemanagement/register")
                        .param("Vehicle.LicenseNumber", "AB-123-C")
                        .param("Vehicle.Brand", "Volkswagen")
                        .param("Vehicle.Type", "Golf")
                        .param("SelectedCustomerId", TestData.CUSTOMER_ID))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/vehiclemanagement"));

        ArgumentCaptor<RegisterVehicle> command = ArgumentCaptor.forClass(RegisterVehicle.class);
        verify(vehicleManagementApi).registerVehicle(command.capture());
        assertThat(command.getValue().messageId()).isNotNull();
        assertThat(command.getValue()).extracting("messageType", "licenseNumber", "brand", "type", "ownerId")
                .containsExactly("RegisterVehicle", "AB-123-C", "Volkswagen", "Golf", TestData.CUSTOMER_ID);
    }

    @Test
    void register_InvalidForm_ShowsTheFormAgain_WithoutTheOwnerList() throws Exception {
        var result = mockMvc.perform(post("/vehiclemanagement/register")
                        .param("Vehicle.LicenseNumber", "ABCD-1-2")
                        .param("Vehicle.Brand", "Volkswagen")
                        .param("SelectedCustomerId", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("vehiclemanagement/new"))
                .andReturn();

        assertThat(result.getResponse().getContentAsString()).contains(
                ">LicenseNumber is not in a valid format.</span>",
                ">The Type field is required.</span>",
                ">Owner is required</span>");
        // Known issue: the owner list is not repopulated here.
        var model = (VehicleManagementNewViewModel) result.getModelAndView().getModel().get("model");
        assertThat(model.getCustomers()).isNull();
        verifyNoInteractions(vehicleManagementApi, customerManagementApi);
    }

    @Test
    void register_LicenseNumberPattern_RequiresThreeGroupsAndAFullMatch() throws Exception {
        // [a-zA-Z] and \d{1,3}, three groups; a full match is required.
        for (String valid : List.of("AB-123-C", "ab-12-cd", "1-2-3", "ABC-DEF-123")) {
            mockMvc.perform(post("/vehiclemanagement/register").param("Vehicle.LicenseNumber", valid)
                            .param("Vehicle.Brand", "b").param("Vehicle.Type", "t").param("SelectedCustomerId", "c"))
                    .andExpect(redirectedUrl("/vehiclemanagement"));
        }
        for (String invalid : List.of("ABCD-1-2", "AB-1234-C", "AB-12", "AB-12-C-D", "A1-12-CD")) {
            mockMvc.perform(post("/vehiclemanagement/register").param("Vehicle.LicenseNumber", invalid)
                            .param("Vehicle.Brand", "b").param("Vehicle.Type", "t").param("SelectedCustomerId", "c"))
                    .andExpect(view().name("vehiclemanagement/new"));
        }
        verify(vehicleManagementApi, times(4)).registerVehicle(any());
    }

    @Test
    void register_ApiRejectsTheLicenseNumber_RetriesFiveTimesThenShowsTheOfflineView() throws Exception {
        // The API's 400 is not handled: retried like every other error, then the Offline view.
        doThrow(HttpClientErrorException.create(HttpStatus.BAD_REQUEST, "Bad Request", null, null, null))
                .when(vehicleManagementApi).registerVehicle(any());

        mockMvc.perform(post("/vehiclemanagement/register").param("Vehicle.LicenseNumber", "AB-123-C")
                        .param("Vehicle.Brand", "b").param("Vehicle.Type", "t").param("SelectedCustomerId", "c"))
                .andExpect(status().isOk())
                .andExpect(view().name("vehiclemanagement/offline"));

        verify(vehicleManagementApi, times(6)).registerVehicle(any());
        verify(customerManagementApi, never()).getCustomers();
    }
}
