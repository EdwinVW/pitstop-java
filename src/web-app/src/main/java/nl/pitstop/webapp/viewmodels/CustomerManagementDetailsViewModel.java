package nl.pitstop.webapp.viewmodels;

import nl.pitstop.webapp.models.Customer;

/** Model of the customer details page; {@code customer} is {@code null} for an unknown id. */
public record CustomerManagementDetailsViewModel(Customer customer) {
}
