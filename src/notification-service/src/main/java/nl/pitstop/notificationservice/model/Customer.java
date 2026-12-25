package nl.pitstop.notificationservice.model;

import nl.pitstop.notificationservice.events.CustomerRegistered;

/**
 * A customer that may receive notifications. A record, because the service never changes a customer
 * after registering it. {@code JdbcClient} maps the columns ({@code CustomerId}, ...) to the components
 * by name; PostgreSQL returns them in lowercase ({@code customerid}), and the mapping matches names
 * case-insensitively.
 */
public record Customer(String customerId, String name, String telephoneNumber, String emailAddress) {

    public static Customer createFrom(CustomerRegistered source) {
        return new Customer(source.customerId(), source.name(), source.telephoneNumber(), source.emailAddress());
    }
}
