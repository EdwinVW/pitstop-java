package nl.pitstop.webapp.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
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
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

import nl.pitstop.webapp.commands.RegisterCustomer;
import nl.pitstop.webapp.restclients.CustomerManagementApi;
import nl.pitstop.webapp.testutils.TestData;
import nl.pitstop.webapp.viewmodels.CustomerManagementDetailsViewModel;
import nl.pitstop.webapp.viewmodels.CustomerManagementViewModel;

@WebMvcTest(CustomerManagementController.class)
class CustomerManagementControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CustomerManagementApi customerManagementApi;

    @Test
    void index_ShowsTheCustomersOfTheApi() throws Exception {
        when(customerManagementApi.getCustomers()).thenReturn(List.of(TestData.customer()));

        var result = mockMvc.perform(get("/customermanagement"))
                .andExpect(status().isOk())
                .andExpect(view().name("customermanagement/index"))
                .andReturn();

        var model = (CustomerManagementViewModel) result.getModelAndView().getModel().get("model");
        assertThat(model.customers()).extracting("name").containsExactly("Jan Jansen");
        // The row links to the details page with the id in the route.
        assertThat(result.getResponse().getContentAsString())
                .contains("location.href = &#39;/customermanagement/details/" + TestData.CUSTOMER_ID + "&#39;");
    }

    @Test
    void index_IsAlsoServedOnSlashIndex() throws Exception {
        when(customerManagementApi.getCustomers()).thenReturn(List.of());

        mockMvc.perform(get("/customermanagement/index"))
                .andExpect(status().isOk())
                .andExpect(view().name("customermanagement/index"));
    }

    @Test
    void index_ApiUnreachable_RetriesFiveTimesThenShowsTheOfflineView() throws Exception {
        when(customerManagementApi.getCustomers()).thenThrow(new ResourceAccessException("Connection refused"));

        mockMvc.perform(get("/customermanagement"))
                .andExpect(status().isOk())
                .andExpect(view().name("customermanagement/offline"))
                .andExpect(content().string(containsString(
                        "Unfortunately the customer management module is offline at the moment. Try again soon.")));

        verify(customerManagementApi, times(6)).getCustomers();
    }

    @Test
    void details_IdInTheRouteOrInTheQueryString() throws Exception {
        when(customerManagementApi.getCustomerById(TestData.CUSTOMER_ID)).thenReturn(TestData.customer());

        for (String url : List.of("/customermanagement/details/" + TestData.CUSTOMER_ID,
                "/customermanagement/details?id=" + TestData.CUSTOMER_ID)) {
            var result = mockMvc.perform(get(url))
                    .andExpect(status().isOk())
                    .andExpect(view().name("customermanagement/details"))
                    .andReturn();
            var model = (CustomerManagementDetailsViewModel) result.getModelAndView().getModel().get("model");
            assertThat(model.customer().getName()).isEqualTo("Jan Jansen");
        }
    }

    @Test
    void details_UnknownCustomer_ApiReturnsNull_TheViewFailsWhileRendering() throws Exception {
        // Known issue: the 404 becomes a null customer, the action succeeds, and the view fails on
        // the customer's name. That is outside the resiliency helper (no retry); in the running app the error page
        // is shown with status 500 (ErrorPageController; MockMvc has no error dispatch).
        when(customerManagementApi.getCustomerById("unknown")).thenReturn(null);

        assertThatThrownBy(() -> mockMvc.perform(get("/customermanagement/details/unknown")))
                .hasMessageContaining("model.customer.name");
        verify(customerManagementApi, times(1)).getCustomerById("unknown");
    }

    @Test
    void newCustomer_ShowsAnEmptyForm() throws Exception {
        mockMvc.perform(get("/customermanagement/new"))
                .andExpect(status().isOk())
                .andExpect(view().name("customermanagement/new"))
                .andExpect(model().attributeExists("model", "modelState"));

        verifyNoInteractions(customerManagementApi);
    }

    @Test
    void register_ValidForm_RegistersTheCustomerWithANewIdAndRedirectsToTheOverview() throws Exception {
        mockMvc.perform(post("/customermanagement/register")
                        .param("Customer.Name", "Jan Jansen")
                        .param("Customer.Address", "Hoofdstraat 1")
                        .param("Customer.PostalCode", "1234 AB")
                        .param("Customer.City", "Amsterdam")
                        .param("Customer.TelephoneNumber", "+31612345678")
                        .param("Customer.EmailAddress", "jan.jansen@example.com"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/customermanagement"));

        ArgumentCaptor<RegisterCustomer> command = ArgumentCaptor.forClass(RegisterCustomer.class);
        verify(customerManagementApi).registerCustomer(command.capture());
        assertThat(command.getValue().messageId()).isNotNull();
        assertThat(command.getValue().messageType()).isEqualTo("RegisterCustomer");
        // A UUID without dashes: 32 lowercase hex characters.
        assertThat(command.getValue().customerId()).matches("[0-9a-f]{32}");
        assertThat(command.getValue()).extracting("name", "address", "postalCode", "city", "telephoneNumber",
                        "emailAddress")
                .containsExactly("Jan Jansen", "Hoofdstraat 1", "1234 AB", "Amsterdam", "+31612345678",
                        "jan.jansen@example.com");
    }

    @Test
    void register_InvalidForm_ShowsTheFormAgainWithTheValidationMessages_WithoutCallingTheApi() throws Exception {
        String html = mockMvc.perform(post("/customermanagement/register")
                        .param("Customer.Name", "   ")      // whitespace only: null, so required
                        .param("Customer.City", "Amsterdam")
                        .param("Customer.EmailAddress", "no-at-sign"))
                .andExpect(status().isOk())
                .andExpect(view().name("customermanagement/new"))
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains(
                "<span class=\"text-danger field-validation-error\" data-valmsg-for=\"Customer.Name\" "
                        + "data-valmsg-replace=\"true\">The Name field is required.</span>",
                ">The Address field is required.</span>",
                ">The Postal code field is required.</span>",
                ">The Phonenumber field is required.</span>",
                ">The Email address field is not a valid e-mail address.</span>",
                // the posted values are shown again, the valid one without the error class
                "class=\"form-control\" data-val=\"true\" data-val-required=\"The City field is required.\" "
                        + "id=\"Customer_City\" name=\"Customer.City\" value=\"Amsterdam\"",
                "id=\"Customer_EmailAddress\" name=\"Customer.EmailAddress\" value=\"no-at-sign\"");
        assertThat(html).doesNotContain(">The City field is required.</span>");
        verifyNoInteractions(customerManagementApi);
    }

    @Test
    void register_ApiFails_RetriesFiveTimesThenShowsTheOfflineView() throws Exception {
        // E.g. a duplicate customer id → 500. The whole action is retried, so the POST is sent 6 times.
        doThrow(HttpServerErrorException.create(HttpStatus.INTERNAL_SERVER_ERROR, "Internal Server Error", null,
                null, null)).when(customerManagementApi).registerCustomer(any());

        mockMvc.perform(post("/customermanagement/register")
                        .param("Customer.Name", "n").param("Customer.Address", "a").param("Customer.PostalCode", "p")
                        .param("Customer.City", "c").param("Customer.TelephoneNumber", "t")
                        .param("Customer.EmailAddress", "e@x"))
                .andExpect(status().isOk())
                .andExpect(view().name("customermanagement/offline"));

        verify(customerManagementApi, times(6)).registerCustomer(any());
    }

    @Test
    void register_NoCustomerFieldsPosted_FailsInsideTheHelper_OfflineView() throws Exception {
        // Known issue: without any Customer.* field the nested model stays null, so there is nothing to
        // validate; the mapping then fails (NullPointerException) → retries → Offline.
        mockMvc.perform(post("/customermanagement/register"))
                .andExpect(status().isOk())
                .andExpect(view().name("customermanagement/offline"));

        verifyNoInteractions(customerManagementApi);
    }
}
