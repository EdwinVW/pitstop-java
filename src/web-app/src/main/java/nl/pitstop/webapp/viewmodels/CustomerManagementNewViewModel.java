package nl.pitstop.webapp.viewmodels;

import jakarta.validation.Valid;
import nl.pitstop.webapp.models.Customer;

/**
 * Model of the "register customer" form; bound from the posted form fields {@code Customer.Name}, ...
 * (a mutable JavaBean, see {@link Customer}). {@code @Valid} makes Bean Validation descend into the
 * customer.
 */
public class CustomerManagementNewViewModel {

    @Valid
    private Customer customer;

    public Customer getCustomer() {
        return customer;
    }

    public void setCustomer(Customer customer) {
        this.customer = customer;
    }
}
