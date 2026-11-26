package nl.pitstop.workshopmanagementapi.domain.exceptions;

/**
 * A business rule of the domain was violated. The API maps it to 409 Conflict when planning a job;
 * when finishing a job it is not mapped and surfaces as a 500 (known issue Q2).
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
