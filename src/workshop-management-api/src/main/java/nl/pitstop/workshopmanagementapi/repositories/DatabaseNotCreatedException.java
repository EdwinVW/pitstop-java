package nl.pitstop.workshopmanagementapi.repositories;

/**
 * The {@code WorkshopManagement} read database does not exist (yet). It is created by the
 * WorkshopManagementEventHandler, not by this service.
 */
public class DatabaseNotCreatedException extends RuntimeException {

    public DatabaseNotCreatedException() {
    }

    public DatabaseNotCreatedException(String message) {
        super(message);
    }

    public DatabaseNotCreatedException(String message, Throwable cause) {
        super(message, cause);
    }
}
