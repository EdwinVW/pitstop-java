package nl.pitstop.workshopmanagementeventhandler.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import nl.pitstop.workshopmanagementeventhandler.events.CustomerRegistered;
import nl.pitstop.workshopmanagementeventhandler.events.MaintenanceJobPlanned;

/** A customer in the WorkshopManagement read model (table {@code Customer}). */
@Entity
@Table(name = "Customer")
public class Customer extends AssignedIdEntity<String> {

    @Id
    @Column(name = "CustomerId")
    private String customerId;

    @Column(name = "Name")
    private String name;

    @Column(name = "TelephoneNumber")
    private String telephoneNumber;

    /** For JPA. */
    protected Customer() {
    }

    public Customer(String customerId, String name, String telephoneNumber) {
        this.customerId = customerId;
        this.name = name;
        this.telephoneNumber = telephoneNumber;
    }

    public static Customer createFrom(CustomerRegistered event) {
        return new Customer(event.customerId(), event.name(), event.telephoneNumber());
    }

    /** A customer that is not known yet when its first maintenance job is planned. */
    public static Customer createFrom(MaintenanceJobPlanned.CustomerInfo customerInfo) {
        return new Customer(customerInfo.id(), customerInfo.name(), customerInfo.telephoneNumber());
    }

    @Override
    public String getId() {
        return customerId;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getName() {
        return name;
    }

    public String getTelephoneNumber() {
        return telephoneNumber;
    }
}
