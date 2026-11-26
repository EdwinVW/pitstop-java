package nl.pitstop.invoiceservice.testdatabuilders;

import nl.pitstop.invoiceservice.model.Customer;
import nl.pitstop.invoiceservice.testutils.TestDataPrimitives;

/**
 * Builds a {@link Customer}.
 */
public class CustomerBuilder {

    private String customerId;
    private String name;
    private String address;
    private String postalCode;
    private String city;

    public CustomerBuilder() {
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

    public CustomerBuilder withCustomerId(String customerId) {
        this.customerId = customerId;
        return this;
    }

    public CustomerBuilder withName(String name) {
        this.name = name;
        return this;
    }

    public CustomerBuilder withAddress(String address) {
        this.address = address;
        return this;
    }

    public CustomerBuilder withPostalCode(String postalCode) {
        this.postalCode = postalCode;
        return this;
    }

    public CustomerBuilder withCity(String city) {
        this.city = city;
        return this;
    }

    public Customer build() {
        return new Customer(customerId, name, address, postalCode, city);
    }

    private void setDefaults() {
        customerId = TestDataPrimitives.randomGuid();
        name = TestDataPrimitives.randomName();
        address = TestDataPrimitives.randomAddress();
        postalCode = TestDataPrimitives.randomPostalCode();
        city = TestDataPrimitives.randomCity();
    }
}
