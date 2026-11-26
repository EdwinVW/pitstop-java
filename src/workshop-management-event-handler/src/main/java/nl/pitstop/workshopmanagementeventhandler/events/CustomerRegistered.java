package nl.pitstop.workshopmanagementeventhandler.events;

import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Event;

/**
 * Consumed from the CustomerManagementAPI. It declares only the fields this service uses; the other fields on the wire (address, ...) are ignored.
 */
public record CustomerRegistered(
        UUID messageId,
        String messageType,
        String customerId,
        String name,
        String telephoneNumber) implements Event {

    /** Convenience constructor that fills {@code messageType} with the class name. */
    public CustomerRegistered(UUID messageId, String customerId, String name, String telephoneNumber) {
        this(messageId, CustomerRegistered.class.getSimpleName(), customerId, name, telephoneNumber);
    }
}
