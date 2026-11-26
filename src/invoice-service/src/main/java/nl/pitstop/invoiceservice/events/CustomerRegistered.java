package nl.pitstop.invoiceservice.events;

import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Event;

/**
 * The fields of {@code CustomerRegistered} this service needs (see {@code contracts/message-catalog.md});
 * the other fields on the wire (telephone number, e-mail address) are ignored.
 */
public record CustomerRegistered(UUID messageId, String messageType, String customerId, String name,
        String address, String postalCode, String city) implements Event {

    public CustomerRegistered(UUID messageId, String customerId, String name, String address, String postalCode,
            String city) {
        this(messageId, CustomerRegistered.class.getSimpleName(), customerId, name, address, postalCode, city);
    }
}
