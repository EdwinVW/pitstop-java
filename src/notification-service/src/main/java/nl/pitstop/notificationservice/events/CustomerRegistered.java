package nl.pitstop.notificationservice.events;

import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Event;

/**
 * The fields of {@code CustomerRegistered} this service needs (see {@code contracts/message-catalog.md});
 * the other fields on the wire (address, postal code, city) are ignored.
 */
public record CustomerRegistered(UUID messageId, String messageType, String customerId, String name,
        String telephoneNumber, String emailAddress) implements Event {

    public CustomerRegistered(UUID messageId, String customerId, String name, String telephoneNumber,
            String emailAddress) {
        this(messageId, CustomerRegistered.class.getSimpleName(), customerId, name, telephoneNumber, emailAddress);
    }
}
