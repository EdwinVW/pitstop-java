package nl.pitstop.workshopmanagementapi.domain.exceptions;

/**
 * The maintenance job to finish does not exist in the workshop planning. The API maps it to 404 Not Found.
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
