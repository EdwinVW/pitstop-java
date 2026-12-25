package nl.pitstop.workshopmanagementapi.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The two database connections of the service. A JDBC URL does not carry the credentials, so each connection is
 * a URL plus user name and password.
 *
 * <p>Environment-variable overrides (relaxed binding):
 * {@code PITSTOP_CONNECTIONSTRINGS_EVENTSTORE_URL} / {@code _USERNAME} / {@code _PASSWORD} and
 * {@code PITSTOP_CONNECTIONSTRINGS_WORKSHOPMANAGEMENT_URL} / {@code _USERNAME} / {@code _PASSWORD}.
 *
 * @param eventStore         the event store, database {@code WorkshopManagementEventStore}
 * @param workshopManagement the read database {@code WorkshopManagement} (owned by the
 *                           WorkshopManagementEventHandler; this service only reads it)
 */
@ConfigurationProperties("pitstop.connection-strings")
public record ConnectionStrings(Connection eventStore, Connection workshopManagement) {

    /**
     * One database connection.
     *
     * @param url      the JDBC URL, {@code jdbc:postgresql://<host>:<port>/<database>}
     * @param username PostgreSQL user name
     * @param password PostgreSQL password
     */
    public record Connection(String url, String username, String password) {
    }
}
