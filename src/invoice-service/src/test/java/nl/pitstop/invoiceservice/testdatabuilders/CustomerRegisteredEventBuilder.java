package nl.pitstop.invoiceservice.testdatabuilders;

import java.util.UUID;

import nl.pitstop.invoiceservice.events.CustomerRegistered;
import nl.pitstop.invoiceservice.testutils.TestDataPrimitives;

public class CustomerRegisteredEventBuilder {

    private String customerId;
    private String name;
    private String address;
    private String postalCode;
    private String city;

    public CustomerRegisteredEventBuilder() {
        setDefaults();
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getName() {
        return name;
    }

    public String getAddress() {
        return address;
    }

    public String getPostalCode() {
        return postalCode;
    }

    public String getCity() {
        return city;
    }

    public CustomerRegisteredEventBuilder withCustomerId(String customerId) {
        this.customerId = customerId;
        return this;
    }

    public CustomerRegisteredEventBuilder withName(String name) {
        this.name = name;
        return this;
    }

    public CustomerRegisteredEventBuilder withAddress(String address) {
        this.address = address;
        return this;
    }

    public CustomerRegisteredEventBuilder withPostalCode(String postalCode) {
        this.postalCode = postalCode;
        return this;
    }

    public CustomerRegisteredEventBuilder withCity(String city) {
        this.city = city;
        return this;
    }

    public CustomerRegistered build() {
        return new CustomerRegistered(UUID.randomUUID(), customerId, name, address, postalCode, city);
    }

    private void setDefaults() {
        customerId = TestDataPrimitives.randomGuid();
        name = TestDataPrimitives.randomName();
        address = TestDataPrimitives.randomAddress();
        postalCode = TestDataPrimitives.randomPostalCode();
        city = TestDataPrimitives.randomCity();
    }
}
