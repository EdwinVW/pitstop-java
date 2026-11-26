package nl.pitstop.workshopmanagementapi.repositories;

/**
 * The aggregate was changed by someone else since it was restored (optimistic concurrency): the stored
 * version no longer equals the expected one. Unchecked, like all exceptions of the service.
 */
public class ConcurrencyException extends RuntimeException {

    public ConcurrencyException() {
    }

    public ConcurrencyException(String message) {
        super(message);
    }

    public ConcurrencyException(String message, Throwable cause) {
        super(message, cause);
    }
}
