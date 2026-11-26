package nl.pitstop.webapp.commands;

import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Command;
import nl.pitstop.webapp.viewmodels.CustomerManagementNewViewModel;

/**
 * Body of {@code POST /api/customers} (CustomerManagementAPI).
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

    /**
     * Creates the command from the form: a new message id, and a new customer id generated as a UUID
     * without dashes.
     */
    public static RegisterCustomer createFrom(CustomerManagementNewViewModel source) {
        return new RegisterCustomer(
                UUID.randomUUID(),
                UUID.randomUUID().toString().replace("-", ""),
                source.getCustomer().getName(),
                source.getCustomer().getAddress(),
                source.getCustomer().getPostalCode(),
                source.getCustomer().getCity(),
                source.getCustomer().getTelephoneNumber(),
                source.getCustomer().getEmailAddress());
    }
}
