package nl.pitstop.customermanagementapi.events;

import java.util.UUID;

import nl.pitstop.customermanagementapi.commands.RegisterCustomer;
import nl.pitstop.infrastructure.messaging.Event;

/**
 * Published after a customer was registered.
 * Wire format: {@code contracts/samples/CustomerRegistered.json}.
 */
public record CustomerRegistered(
        UUID messageId,
        String messageType,
        String customerId,
        String name,
        String address,
        String postalCode,
        String city,
        String telephoneNumber,
        String emailAddress) implements Event {

    /** Convenience constructor that fills {@code messageType} with the class name. */
    public CustomerRegistered(UUID messageId, String customerId, String name, String address, String postalCode,
            String city, String telephoneNumber, String emailAddress) {
        this(messageId, CustomerRegistered.class.getSimpleName(), customerId, name, address, postalCode, city,
                telephoneNumber, emailAddress);
    }

    /**
     * Creates the event from the command: the event gets a new message id; all other fields are copied
     * from the command (not from the stored entity).
     */
    public static CustomerRegistered createFrom(RegisterCustomer command) {
        return new CustomerRegistered(
                UUID.randomUUID(),
                command.customerId(),
                command.name(),
                command.address(),
                command.postalCode(),
                command.city(),
                command.telephoneNumber(),
                command.emailAddress());
    }
}
