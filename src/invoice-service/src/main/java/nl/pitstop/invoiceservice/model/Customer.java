package nl.pitstop.invoiceservice.model;

import nl.pitstop.invoiceservice.events.CustomerRegistered;

/**
 * A customer that can be invoiced. A record, because the service never changes a customer after registering
 * it. {@code JdbcClient} maps the columns ({@code CustomerId}, ...) to the components by name; PostgreSQL
 * returns them in lowercase ({@code customerid}), and the mapping matches names case-insensitively.
 * Address, postal code and city may be {@code null} (nullable columns).
 */
public record Customer(String customerId, String name, String address, String postalCode, String city) {

    public static Customer createFrom(CustomerRegistered source) {
        return new Customer(source.customerId(), source.name(), source.address(), source.postalCode(),
                source.city());
    }
}
