package nl.pitstop.notificationservice.testdatabuilders;

import java.util.UUID;

import nl.pitstop.notificationservice.events.CustomerRegistered;
import nl.pitstop.notificationservice.testutils.TestDataPrimitives;

public class CustomerRegisteredEventBuilder {

    private String customerId;
    private String name;
    private String telephoneNumber;
    private String emailAddress;

    public CustomerRegisteredEventBuilder() {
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

    public CustomerRegisteredEventBuilder withCustomerId(String customerId) {
        this.customerId = customerId;
        return this;
    }

    public CustomerRegisteredEventBuilder withName(String name) {
        this.name = name;
        return this;
    }

    public CustomerRegisteredEventBuilder withTelephoneNumber(String telephoneNumber) {
        this.telephoneNumber = telephoneNumber;
        return this;
    }

    public CustomerRegisteredEventBuilder withEmailAddress(String emailAddress) {
        this.emailAddress = emailAddress;
        return this;
    }

    public CustomerRegistered build() {
        return new CustomerRegistered(UUID.randomUUID(), customerId, name, telephoneNumber, emailAddress);
    }

    private void setDefaults() {
        customerId = TestDataPrimitives.randomGuid();
        String randomName = TestDataPrimitives.randomName();
        name = randomName;
        telephoneNumber = TestDataPrimitives.randomPhoneNumber();
        emailAddress = TestDataPrimitives.randomEmailAddress(randomName);
    }
}
