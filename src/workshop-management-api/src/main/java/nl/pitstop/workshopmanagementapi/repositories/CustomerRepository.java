package nl.pitstop.workshopmanagementapi.repositories;

import java.util.List;

import nl.pitstop.workshopmanagementapi.repositories.model.Customer;

/** Read access to the customers in the {@code WorkshopManagement} read database. */
public interface CustomerRepository {

    List<Customer> getCustomers();

    /** @return the customer, or {@code null} when it does not exist */
    Customer getCustomer(String customerId);
}
