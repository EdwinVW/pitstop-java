package nl.pitstop.customermanagementapi.controllers;

import static org.assertj.core.api.Assertions.assertThat;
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

import nl.pitstop.customermanagementapi.dataaccess.CustomerRepository;
import nl.pitstop.customermanagementapi.events.CustomerRegistered;
import nl.pitstop.customermanagementapi.model.Customer;
import nl.pitstop.infrastructure.messaging.MessagePublisher;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Web-layer tests for {@link CustomersController}: the routes, status codes, headers and bodies of
 * the controller, with the repository and the publisher mocked (no database, no RabbitMQ).
 */
@WebMvcTest(CustomersController.class)
class CustomersControllerTest {

    private static final String CUSTOMER_ID = "3f8a1c2e9b7d4e6fa0c5d3b2e1f4a6c7";

    // Same content as contracts/samples/commands/RegisterCustomer.json.
    private static final String REGISTER_CUSTOMER_JSON = """
            {
              "messageId": "7d9e1f3a-8b0c-4d2e-8f6a-7b8c9d0e1fc6",
              "messageType": "RegisterCustomer",
              "customerId": "3f8a1c2e9b7d4e6fa0c5d3b2e1f4a6c7",
              "name": "Jan Jansen",
              "address": "Hoofdstraat 1",
              "postalCode": "1234 AB",
              "city": "Amsterdam",
              "telephoneNumber": "+31612345678",
              "emailAddress": "jan.jansen@example.com"
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CustomerRepository customerRepository;

    @MockitoBean
    private MessagePublisher messagePublisher;

    @Test
    void getAll_ReturnsAllCustomers() throws Exception {
        when(customerRepository.findAll()).thenReturn(List.of(janJansen(),
                new Customer("other", "Piet", null, null, null, null, null)));

        mockMvc.perform(get("/api/customers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].customerId").value(CUSTOMER_ID))
                .andExpect(jsonPath("$[1].name").value("Piet"))
                // null values are written as null
                .andExpect(content().string(containsString("\"address\":null")));
    }

    @Test
    void getByCustomerId_ExistingCustomer_Returns200WithCustomer() throws Exception {
        when(customerRepository.findByCustomerId(CUSTOMER_ID)).thenReturn(Optional.of(janJansen()));

        mockMvc.perform(get("/api/customers/{customerId}", CUSTOMER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerId").value(CUSTOMER_ID))
                .andExpect(jsonPath("$.name").value("Jan Jansen"))
                .andExpect(jsonPath("$.address").value("Hoofdstraat 1"))
                .andExpect(jsonPath("$.postalCode").value("1234 AB"))
                .andExpect(jsonPath("$.city").value("Amsterdam"))
                .andExpect(jsonPath("$.telephoneNumber").value("+31612345678"))
                .andExpect(jsonPath("$.emailAddress").value("jan.jansen@example.com"))
                // The Persistable methods of the entity must not leak into the JSON.
                .andExpect(jsonPath("$.id").doesNotExist())
                .andExpect(jsonPath("$.new").doesNotExist());
    }

    @Test
    void getByCustomerId_UnknownCustomer_Returns404() throws Exception {
        when(customerRepository.findByCustomerId(anyString())).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/customers/{customerId}", "unknown"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(""));
    }

    @Test
    void register_ValidCommand_Returns201WithLocationAndPublishesEvent() throws Exception {
        mockMvc.perform(post("/api/customers").contentType(MediaType.APPLICATION_JSON).content(REGISTER_CUSTOMER_JSON))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/customers/" + CUSTOMER_ID))
                .andExpect(jsonPath("$.customerId").value(CUSTOMER_ID))
                .andExpect(jsonPath("$.emailAddress").value("jan.jansen@example.com"));

        ArgumentCaptor<Customer> stored = ArgumentCaptor.forClass(Customer.class);
        verify(customerRepository).saveAndFlush(stored.capture());
        assertThat(stored.getValue().getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(stored.getValue().isNew()).isTrue();

        ArgumentCaptor<CustomerRegistered> published = ArgumentCaptor.forClass(CustomerRegistered.class);
        verify(messagePublisher).publishMessage(eq("CustomerRegistered"), published.capture(), eq(""));
        assertThat(published.getValue().customerId()).isEqualTo(CUSTOMER_ID);
        assertThat(published.getValue().name()).isEqualTo("Jan Jansen");
    }

    @Test
    void register_DatabaseError_Returns500WithoutBodyAndDoesNotPublish() throws Exception {
        when(customerRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate key"));

        mockMvc.perform(post("/api/customers").contentType(MediaType.APPLICATION_JSON).content(REGISTER_CUSTOMER_JSON))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(""));

        verify(messagePublisher, never()).publishMessage(anyString(), any(), anyString());
    }

    @Test
    void register_MalformedJson_Returns400WithoutBody() throws Exception {
        assertBadRequest("{ \"customerId\": ");
    }

    @Test
    void register_EmptyBody_Returns400WithoutBody() throws Exception {
        assertBadRequest("");
    }

    @Test
    void register_NullBody_Returns400WithoutBody() throws Exception {
        assertBadRequest("null");
    }

    @Test
    void register_InvalidMessageId_Returns400WithoutBody() throws Exception {
        assertBadRequest(REGISTER_CUSTOMER_JSON.replace("7d9e1f3a-8b0c-4d2e-8f6a-7b8c9d0e1fc6", "not-a-uuid"));
    }

    private void assertBadRequest(String body) throws Exception {
        mockMvc.perform(post("/api/customers").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(""));

        verify(customerRepository, never()).saveAndFlush(any());
        verify(messagePublisher, never()).publishMessage(anyString(), any(), anyString());
    }

    private static Customer janJansen() {
        return new Customer(CUSTOMER_ID, "Jan Jansen", "Hoofdstraat 1", "1234 AB", "Amsterdam", "+31612345678",
                "jan.jansen@example.com");
    }
}
