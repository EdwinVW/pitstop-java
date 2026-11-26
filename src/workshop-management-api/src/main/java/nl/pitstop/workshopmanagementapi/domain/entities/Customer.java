package nl.pitstop.workshopmanagementapi.domain.entities;

import nl.pitstop.workshopmanagementapi.domain.core.Entity;

/** The customer of a maintenance job, as known within the workshop planning. The id is the customer id. */
public class Customer extends Entity<String> {

    private final String name;
    private final String telephoneNumber;

    public Customer(String customerId, String name, String telephoneNumber) {
        super(customerId);
        this.name = name;
        this.telephoneNumber = telephoneNumber;
    }

    public String getName() {
        return name;
    }

    public String getTelephoneNumber() {
        return telephoneNumber;
    }
}
