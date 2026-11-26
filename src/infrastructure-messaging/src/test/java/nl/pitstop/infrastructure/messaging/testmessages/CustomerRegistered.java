package nl.pitstop.infrastructure.messaging.testmessages;

import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Event;

public record CustomerRegistered(UUID messageId, String messageType, String customerId, String name,
        String address, String postalCode, String city, String telephoneNumber, String emailAddress)
        implements Event {

    public CustomerRegistered(UUID messageId, String customerId, String name, String address,
            String postalCode, String city, String telephoneNumber, String emailAddress) {
        this(messageId, CustomerRegistered.class.getSimpleName(), customerId, name, address, postalCode, city,
                telephoneNumber, emailAddress);
    }
}
