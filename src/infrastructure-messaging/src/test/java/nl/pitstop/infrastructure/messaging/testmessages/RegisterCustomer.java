package nl.pitstop.infrastructure.messaging.testmessages;

import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Command;

public record RegisterCustomer(UUID messageId, String messageType, String customerId, String name,
        String address, String postalCode, String city, String telephoneNumber, String emailAddress)
        implements Command {

    public RegisterCustomer(UUID messageId, String customerId, String name, String address,
            String postalCode, String city, String telephoneNumber, String emailAddress) {
        this(messageId, RegisterCustomer.class.getSimpleName(), customerId, name, address, postalCode, city,
                telephoneNumber, emailAddress);
    }
}
