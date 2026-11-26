package nl.pitstop.workshopmanagementapi.testdatabuilders;

import nl.pitstop.workshopmanagementapi.domain.entities.Customer;
import nl.pitstop.workshopmanagementapi.testutils.TestDataPrimitives;

public class CustomerBuilder {

    private String id;
    private String name;
    private String telephoneNumber;

    public CustomerBuilder() {
        setDefaults();
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getTelephoneNumber() {
        return telephoneNumber;
    }

    public CustomerBuilder withId(String id) {
        this.id = id;
        return this;
    }

    public CustomerBuilder withName(String name) {
        this.name = name;
        return this;
    }

    public CustomerBuilder withTelephoneNumber(String telephoneNumber) {
        this.telephoneNumber = telephoneNumber;
        return this;
    }

    public Customer build() {
        return new Customer(id, name, telephoneNumber);
    }

    private void setDefaults() {
        id = TestDataPrimitives.randomGuid();
        name = TestDataPrimitives.randomName();
        telephoneNumber = TestDataPrimitives.randomPhoneNumber();
    }
}
