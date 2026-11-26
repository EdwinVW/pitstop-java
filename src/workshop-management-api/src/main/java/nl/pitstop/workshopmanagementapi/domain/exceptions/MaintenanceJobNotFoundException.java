package nl.pitstop.workshopmanagementapi.domain.exceptions;

/**
 * The maintenance job to finish does not exist in the workshop planning. The API does not map it,
 * so it surfaces as a 500 instead of a 404 (known issue Q2).
 */
public class MaintenanceJobNotFoundException extends RuntimeException {

    public MaintenanceJobNotFoundException() {
        super();
    }

    public MaintenanceJobNotFoundException(String message) {
        super(message);
    }

    public MaintenanceJobNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
