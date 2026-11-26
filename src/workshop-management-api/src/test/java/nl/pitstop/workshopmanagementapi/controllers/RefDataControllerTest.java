package nl.pitstop.workshopmanagementapi.controllers;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import nl.pitstop.workshopmanagementapi.repositories.CustomerRepository;
import nl.pitstop.workshopmanagementapi.repositories.VehicleRepository;
import nl.pitstop.workshopmanagementapi.repositories.model.Customer;
import nl.pitstop.workshopmanagementapi.repositories.model.Vehicle;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

/** Web-layer tests for {@link RefDataController}, with the repositories mocked (no database). */
@WebMvcTest(RefDataController.class)
class RefDataControllerTest {

    private static final Customer JAN = new Customer("3f8a1c2e9b7d4e6fa0c5d3b2e1f4a6c7", "Jan Jansen", "+31612345678");
    private static final Vehicle GOLF = new Vehicle("AB-123-C", "Volkswagen", "Golf", "3f8a1c2e9b7d4e6fa0c5d3b2e1f4a6c7");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CustomerRepository customerRepository;

    @MockitoBean
    private VehicleRepository vehicleRepository;

    @Test
    void getCustomers_ReturnsAllCustomers() throws Exception {
        when(customerRepository.getCustomers()).thenReturn(List.of(JAN, new Customer("other", "Piet", null)));

        mockMvc.perform(get("/api/refdata/customers"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [{"customerId":"3f8a1c2e9b7d4e6fa0c5d3b2e1f4a6c7","name":"Jan Jansen","telephoneNumber":"+31612345678"},
                         {"customerId":"other","name":"Piet","telephoneNumber":null}]
                        """, JsonCompareMode.STRICT));
    }

    @Test
    void getCustomerByCustomerId_ExistingCustomer_Returns200() throws Exception {
        when(customerRepository.getCustomer(JAN.customerId())).thenReturn(JAN);

        mockMvc.perform(get("/api/refdata/customers/{customerId}", JAN.customerId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Jan Jansen"));
    }

    @Test
    void getCustomerByCustomerId_UnknownCustomer_Returns404() throws Exception {
        mockMvc.perform(get("/api/refdata/customers/{customerId}", "unknown"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(""));
    }

    @Test
    void getVehicles_ReturnsAllVehicles() throws Exception {
        when(vehicleRepository.getVehicles()).thenReturn(List.of(GOLF));

        mockMvc.perform(get("/api/refdata/vehicles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].licenseNumber").value("AB-123-C"));
    }

    @Test
    void getVehicleByLicenseNumber_ExistingVehicle_Returns200WithTheOwner() throws Exception {
        when(vehicleRepository.getVehicle("AB-123-C")).thenReturn(GOLF);

        // Unlike the vehicles in the planning (known issue Q4), the refdata vehicle has its ownerId.
        mockMvc.perform(get("/api/refdata/vehicles/{licenseNumber}", "AB-123-C"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"licenseNumber":"AB-123-C","brand":"Volkswagen","type":"Golf","ownerId":"3f8a1c2e9b7d4e6fa0c5d3b2e1f4a6c7"}
                        """, JsonCompareMode.STRICT));
    }

    @Test
    void getVehicleByLicenseNumber_UnknownVehicle_Returns404() throws Exception {
        mockMvc.perform(get("/api/refdata/vehicles/{licenseNumber}", "XX-999-X"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(""));
    }
}
