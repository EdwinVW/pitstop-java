package nl.pitstop.infrastructure.messaging.configuration;

/** Thrown when the RabbitMQ configuration of a service is missing or invalid. */
public class InvalidConfigurationException extends RuntimeException {

    public InvalidConfigurationException(String message) {
        super(message);
    }

    public InvalidConfigurationException(String message, Throwable cause) {
        super(message, cause);
    }
}
