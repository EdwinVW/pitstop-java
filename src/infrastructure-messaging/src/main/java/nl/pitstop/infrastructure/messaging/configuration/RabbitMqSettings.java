package nl.pitstop.infrastructure.messaging.configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * Connection settings for RabbitMQ, for both the publisher and the handler.
 *
 * <p>Services bind it with {@code @ConfigurationProperties("pitstop.rabbitmq-publisher")} or
 * {@code @ConfigurationProperties("pitstop.rabbitmq-handler")}. This library has no Spring dependency,
 * so the binding annotation lives in the service.
 *
 * <p>Defaults: {@code port} 5672, {@code virtualHost} {@code /}, {@code routingKey} {@code ""}.
 * Call {@link #validate(boolean)} to check the required settings; the publisher and handler
 * constructors do that too.
 *
 * @param host        RabbitMQ host name (required)
 * @param virtualHost virtual host (default {@code /})
 * @param port        AMQP port (default 5672)
 * @param username    user name (required)
 * @param password    password (required)
 * @param exchange    exchange to publish to or bind to (required; Pitstop uses {@code Pitstop})
 * @param queue       queue to consume from (required for a handler; ignored by a publisher)
 * @param routingKey  routing key used to bind the queue (default {@code ""}; ignored by a publisher)
 */
public record RabbitMqSettings(
        String host,
        String virtualHost,
        Integer port,
        String username,
        String password,
        String exchange,
        String queue,
        String routingKey) {

    public static final int DEFAULT_PORT = 5672;
    public static final String DEFAULT_VIRTUAL_HOST = "/";

    public RabbitMqSettings {
        if (virtualHost == null || virtualHost.isEmpty()) {
            virtualHost = DEFAULT_VIRTUAL_HOST;
        }
        if (port == null) {
            port = DEFAULT_PORT;
        }
        if (routingKey == null) {
            routingKey = "";
        }
    }

    /**
     * Check that all required settings are present. All errors are collected and reported at once.
     *
     * <p>There is no check for a non-numeric port: {@code port} is typed, so Spring's binder already
     * rejects a non-numeric value at startup.
     *
     * @param isHandler {@code true} for a message handler, which also requires a {@code queue}
     * @throws InvalidConfigurationException listing every missing setting
     */
    public void validate(boolean isHandler) {
        List<String> errors = new ArrayList<>();
        requireSetting(host, "host", errors);
        requireSetting(username, "username", errors);
        requireSetting(password, "password", errors);
        requireSetting(exchange, "exchange", errors);
        if (isHandler) {
            requireSetting(queue, "queue", errors);
        }

        if (!errors.isEmpty()) {
            throw new InvalidConfigurationException(
                    "Invalid RabbitMQ configuration:" + System.lineSeparator()
                            + String.join(System.lineSeparator(), errors));
        }
    }

    /** Overridden so that logging the settings never reveals the password. */
    @Override
    public String toString() {
        return "RabbitMqSettings[host=" + host
                + ", virtualHost=" + virtualHost
                + ", port=" + port
                + ", username=" + username
                + ", password=" + maskedPassword()
                + ", exchange=" + exchange
                + ", queue=" + queue
                + ", routingKey=" + routingKey + "]";
    }

    /** The password replaced by one {@code *} per character, for the startup log. */
    public String maskedPassword() {
        return password == null ? "" : "*".repeat(password.length());
    }

    private static void requireSetting(String value, String name, List<String> errors) {
        if (value == null || value.isEmpty()) {
            errors.add("Required config-setting '" + name + "' not found.");
        }
    }
}
