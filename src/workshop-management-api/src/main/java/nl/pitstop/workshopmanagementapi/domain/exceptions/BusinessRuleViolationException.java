package nl.pitstop.workshopmanagementapi.domain.exceptions;

/**
 * A business rule of the domain was violated. The API maps it to 409 Conflict.
 */
public class BusinessRuleViolationException extends RuntimeException {

    public BusinessRuleViolationException() {
        super();
    }

    public BusinessRuleViolationException(String message) {
        super(message);
    }

    public BusinessRuleViolationException(String message, Throwable cause) {
        super(message, cause);
    }
}
