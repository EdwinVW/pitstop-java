package nl.pitstop.workshopmanagementapi.domain.exceptions;

/** A value object was created with an invalid value. */
public class InvalidValueException extends RuntimeException {

    public InvalidValueException() {
        super();
    }

    public InvalidValueException(String message) {
        super(message);
    }

    public InvalidValueException(String message, Throwable cause) {
        super(message, cause);
    }
}
