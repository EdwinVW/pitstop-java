package nl.pitstop.customermanagementapi.commands;

import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Command;

/**
 * Command to register a new customer; the body of {@code POST /api/customers}.
 * Wire format: {@code contracts/samples/commands/RegisterCustomer.json}.
 */
public record RegisterCustomer(
        UUID messageId,
        String messageType,
        String customerId,
        String name,
        String address,
        String postalCode,
        String city,
        String telephoneNumber,
        String emailAddress) implements Command {

    /** Convenience constructor that fills {@code messageType} with the class name. */
    public RegisterCustomer(UUID messageId, String customerId, String name, String address, String postalCode,
            String city, String telephoneNumber, String emailAddress) {
        this(messageId, RegisterCustomer.class.getSimpleName(), customerId, name, address, postalCode, city,
                telephoneNumber, emailAddress);
    }
}
