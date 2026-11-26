package nl.pitstop.webapp.restclients;

import java.util.List;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.PostExchange;

import nl.pitstop.webapp.commands.RegisterCustomer;
import nl.pitstop.webapp.models.Customer;

/**
 * The CustomerManagementAPI as the WebApp sees it. The paths are relative to the base URL {@code http://<host:port>/api}.
 *
 * <p>The annotated interface serves two purposes: Spring generates the HTTP client from it, and
 * the controllers depend on it. The implementation they get is {@link RestCustomerManagementApi}, which wraps
 * the generated client and maps a 404 to {@code null}.
 */
public interface CustomerManagementApi {

    @GetExchange("/customers")
    List<Customer> getCustomers();

    /** The customer, or {@code null} when the API answers 404. */
    @GetExchange("/customers/{id}")
    Customer getCustomerById(@PathVariable("id") String customerId);

    @PostExchange("/customers")
    void registerCustomer(@RequestBody RegisterCustomer command);
}
