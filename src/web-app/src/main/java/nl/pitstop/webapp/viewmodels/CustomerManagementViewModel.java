package nl.pitstop.webapp.viewmodels;

import java.util.List;

import nl.pitstop.webapp.models.Customer;

/** Model of the customer overview. */
public record CustomerManagementViewModel(List<Customer> customers) {
}
