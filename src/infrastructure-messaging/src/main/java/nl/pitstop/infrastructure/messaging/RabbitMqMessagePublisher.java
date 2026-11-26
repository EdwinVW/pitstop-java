package nl.pitstop.infrastructure.messaging;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.BuiltinExchangeType;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import nl.pitstop.infrastructure.messaging.configuration.RabbitMqSettings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * RabbitMQ implementation of the {@link MessagePublisher}.
 *
 * <p>Connects in the constructor, with up to 9 retries 5 seconds apart. Messages go to
 * the fanout exchange from the settings with a {@code MessageType} header, content type
 * {@code application/json} and a UTF-8 JSON body.
 *
 * <p>Create one instance per service (a Spring singleton) and {@link #close()} it on shutdown.
 */
public final class RabbitMqMessagePublisher implements MessagePublisher, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(RabbitMqMessagePublisher.class);

    private static final int CONNECT_RETRIES = 9;
    private static final Duration CONNECT_RETRY_DELAY = Duration.ofSeconds(5);

    private final RabbitMqSettings settings;
    private final ConnectionFactory connectionFactory;
    private Connection connection;
    private Channel channel;

    /**
     * Create a publisher and connect to RabbitMQ.
     *
     * @throws nl.pitstop.infrastructure.messaging.configuration.InvalidConfigurationException when a
     *         required setting is missing
     * @throws IllegalStateException when no connection could be made after all retries
     */
    public RabbitMqMessagePublisher(RabbitMqSettings settings) {
        this(settings, new ConnectionFactory());
    }

    /** For tests: lets them pass a mocked {@link ConnectionFactory}. */
    RabbitMqMessagePublisher(RabbitMqSettings settings, ConnectionFactory connectionFactory) {
        settings.validate(false);
        this.settings = settings;
        this.connectionFactory = connectionFactory;

        log.info("""
                Create RabbitMQ message-publisher instance using config:
                 - Host: {}
                 - VirtualHost: {}
                 - Port: {}
                 - UserName: {}
                 - Password: {}
                 - Exchange: {}""",
                settings.host(), settings.virtualHost(), settings.port(), settings.username(),
                settings.maskedPassword(), settings.exchange());

        Retry.run(CONNECT_RETRIES, CONNECT_RETRY_DELAY, "connecting to RabbitMQ", this::connect);
    }

    /**
     * Publish a message. {@code synchronized}, because a RabbitMQ {@link Channel} must not be used by
     * several threads at once, and a web service publishes from many request threads.
     *
     * @throws UncheckedIOException when the broker cannot be reached
     */
    @Override
    public synchronized void publishMessage(String messageType, Object message, String routingKey) {
        byte[] body = MessageSerializer.serialize(message).getBytes(StandardCharsets.UTF_8);

        // Known issue (Q8): no deliveryMode is set, so messages are transient (non-persistent).
        // The contentType is part of the wire format (ADR-0010).
        AMQP.BasicProperties properties = new AMQP.BasicProperties.Builder()
                .contentType("application/json")
                .headers(Map.of("MessageType", messageType))
                .build();

        try {
            channel.basicPublish(settings.exchange(), routingKey, false, properties, body);
        } catch (IOException ex) {
            throw new UncheckedIOException("Error publishing message of type " + messageType, ex);
        }
    }

    /** Close the channel and the connection. */
    @Override
    public synchronized void close() {
        try {
            if (channel != null && channel.isOpen()) {
                channel.close();
            }
            if (connection != null && connection.isOpen()) {
                connection.close();
            }
        } catch (Exception ex) {
            // Closing during shutdown; nothing sensible left to do.
            log.warn("Error closing RabbitMQ connection: {}", ex.toString());
        } finally {
            channel = null;
            connection = null;
        }
    }

    private void connect() throws Exception {
        connectionFactory.setHost(settings.host());
        connectionFactory.setVirtualHost(settings.virtualHost());
        connectionFactory.setPort(settings.port());
        connectionFactory.setUsername(settings.username());
        connectionFactory.setPassword(settings.password());
        // Automatic connection recovery is the Java client's default.

        connection = connectionFactory.newConnection();
        try {
            channel = connection.createChannel();
            channel.exchangeDeclare(settings.exchange(), BuiltinExchangeType.FANOUT, true, false, null);
        } catch (Exception ex) {
            // Don't leak the connection when this attempt fails half-way; the next attempt opens a new one.
            connection.abort();
            throw ex;
        }
    }
}
