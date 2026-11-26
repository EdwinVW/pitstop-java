package nl.pitstop.notificationservice.testdatabuilders;

import nl.pitstop.notificationservice.model.Customer;
import nl.pitstop.notificationservice.testutils.TestDataPrimitives;

public class CustomerBuilder {

    private String customerId;
    private String name;
    private String telephoneNumber;
    private String emailAddress;

    public CustomerBuilder() {
        setDefaults();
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

    public String getEmailAddress() {
        return emailAddress;
    }

    public CustomerBuilder withCustomerId(String customerId) {
        this.customerId = customerId;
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

    public CustomerBuilder withEmailAddress(String emailAddress) {
        this.emailAddress = emailAddress;
        return this;
    }

    public Customer build() {
        return new Customer(customerId, name, telephoneNumber, emailAddress);
    }

    private void setDefaults() {
        customerId = TestDataPrimitives.randomGuid();
        String randomName = TestDataPrimitives.randomName();
        name = randomName;
        telephoneNumber = TestDataPrimitives.randomPhoneNumber();
        emailAddress = TestDataPrimitives.randomEmailAddress(randomName);
    }
}
