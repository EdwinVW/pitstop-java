package nl.pitstop.webapp.restclients;

import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

import nl.pitstop.webapp.commands.RegisterCustomer;
import nl.pitstop.webapp.configuration.ApiServiceLocations;
import nl.pitstop.webapp.models.Customer;

/**
 * The REST client of the CustomerManagementAPI: builds the HTTP Interface client on the base URL from the
 * configuration, and maps a 404 on a "get by id" to {@code null}. Every other error status throws (an
 * {@code HttpStatusCodeException}), and so do connection errors.
 */
@Component
public class RestCustomerManagementApi implements CustomerManagementApi {

    private final CustomerManagementApi restClient;

    public RestCustomerManagementApi(ApiServiceLocations apiServiceLocations, RestClient.Builder restClientBuilder) {
        RestClient client = restClientBuilder
                .baseUrl(ApiServiceLocations.baseUrl(apiServiceLocations.customerManagementApi()))
                .build();
        this.restClient = HttpServiceProxyFactory.builderFor(RestClientAdapter.create(client)).build()
                .createClient(CustomerManagementApi.class);
    }

    @Override
    public List<Customer> getCustomers() {
        return restClient.getCustomers();
    }

    @Override
    public Customer getCustomerById(String customerId) {
        try {
            return restClient.getCustomerById(customerId);
        } catch (HttpClientErrorException.NotFound ex) {
            return null;
        }
    }

    @Override
    public void registerCustomer(RegisterCustomer command) {
        restClient.registerCustomer(command);
    }
}
