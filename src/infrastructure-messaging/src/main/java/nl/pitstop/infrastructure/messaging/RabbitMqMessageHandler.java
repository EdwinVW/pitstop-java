package nl.pitstop.infrastructure.messaging;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

import com.rabbitmq.client.BuiltinExchangeType;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import com.rabbitmq.client.Delivery;
import nl.pitstop.infrastructure.messaging.configuration.RabbitMqSettings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * RabbitMQ implementation of the {@link MessageHandler}.
 *
 * <p>{@link #start(MessageHandlerCallback)} connects (up to 9 retries, 5 seconds apart), declares the
 * durable fanout exchange and the durable, non-exclusive queue from the settings, binds them, and
 * consumes with manual acknowledgement. A message is acked only when the callback returns {@code true}.
 */
public class RabbitMqMessageHandler implements MessageHandler {

    private static final Logger log = LoggerFactory.getLogger(RabbitMqMessageHandler.class);

    private static final int CONNECT_RETRIES = 9;
    private static final Duration CONNECT_RETRY_DELAY = Duration.ofSeconds(5);
    private static final String MESSAGE_TYPE_HEADER = "MessageType";

    private final RabbitMqSettings settings;
    private final ConnectionFactory connectionFactory;
    private Connection connection;
    private Channel channel;
    private String consumerTag;
    private MessageHandlerCallback callback;

    // One constructor that takes the settings record (rather than overloads per combination of settings).

    /**
     * Create a handler. It does not connect until {@link #start(MessageHandlerCallback)} is called.
     *
     * @throws nl.pitstop.infrastructure.messaging.configuration.InvalidConfigurationException when a
     *         required setting (including {@code queue}) is missing
     */
    public RabbitMqMessageHandler(RabbitMqSettings settings) {
        this(settings, new ConnectionFactory());
    }

    /** For tests: lets them pass a mocked {@link ConnectionFactory}. */
    RabbitMqMessageHandler(RabbitMqSettings settings, ConnectionFactory connectionFactory) {
        settings.validate(true);
        this.settings = settings;
        this.connectionFactory = connectionFactory;

        log.info("""
                Create RabbitMQ message-handler instance using config:
                 - Host: {}
                 - VirtualHost: {}
                 - Port: {}
                 - UserName: {}
                 - Password: {}
                 - Exchange: {}
                 - Queue: {}
                 - RoutingKey: {}""",
                settings.host(), settings.virtualHost(), settings.port(), settings.username(),
                settings.maskedPassword(), settings.exchange(), settings.queue(), settings.routingKey());
    }

    /**
     * Connect and start consuming.
     *
     * @throws IllegalStateException when no connection could be made after all retries
     */
    @Override
    public void start(MessageHandlerCallback callback) {
        this.callback = callback;
        Retry.run(CONNECT_RETRIES, CONNECT_RETRY_DELAY, "connecting to RabbitMQ", this::connectAndConsume);
    }

    /** Cancel the consumer and close the channel and the connection. */
    @Override
    public void stop() {
        if (channel == null) {
            return; // never started (or the start failed)
        }
        try {
            channel.basicCancel(consumerTag);
            channel.close(200, "Goodbye");
            connection.close();
        } catch (Exception ex) {
            // Stopping during shutdown; nothing sensible left to do.
            log.warn("Error closing RabbitMQ connection: {}", ex.toString());
        }
    }

    private void connectAndConsume() throws Exception {
        connectionFactory.setHost(settings.host());
        connectionFactory.setVirtualHost(settings.virtualHost());
        connectionFactory.setPort(settings.port());
        connectionFactory.setUsername(settings.username());
        connectionFactory.setPassword(settings.password());
        // The Java client recovers connections, channels, queues, bindings and consumers automatically
        // by default.

        connection = connectionFactory.newConnection();
        try {
            channel = connection.createChannel();
            channel.exchangeDeclare(settings.exchange(), BuiltinExchangeType.FANOUT, true, false, null);
            channel.queueDeclare(settings.queue(), true, false, false, null);
            channel.queueBind(settings.queue(), settings.exchange(), settings.routingKey());
            // No basicQos, so the prefetch count is unlimited.
            consumerTag = channel.basicConsume(settings.queue(), false,
                    (tag, delivery) -> handleDelivery(delivery),
                    tag -> log.warn("Consumer {} of queue {} was cancelled by the broker", tag, settings.queue()));
        } catch (Exception ex) {
            // Don't leak the connection when this attempt fails half-way; the next attempt opens a new one.
            connection.abort();
            throw ex;
        }
    }

    private void handleDelivery(Delivery delivery) throws IOException {
        boolean handled;
        try {
            String messageType = readMessageType(delivery);
            String body = new String(delivery.getBody(), StandardCharsets.UTF_8);
            handled = callback.handleMessage(messageType, body);
        } catch (Exception ex) {
            // Catch-all: an exception escaping a delivery callback makes the Java client close the
            // channel, which would silently stop this service from consuming. The message stays unacked,
            // and the service keeps consuming.
            log.error("Error handling message with delivery tag {}", delivery.getEnvelope().getDeliveryTag(), ex);
            return;
        }

        if (handled) {
            channel.basicAck(delivery.getEnvelope().getDeliveryTag(), false);
        }
        // Known issue (Q13): when the callback returns false, the message is neither acked nor
        // nacked. It stays unacked until the channel closes, and is then redelivered.
    }

    private static String readMessageType(Delivery delivery) {
        Map<String, Object> headers = delivery.getProperties().getHeaders();
        Object messageType = headers == null ? null : headers.get(MESSAGE_TYPE_HEADER);
        if (messageType == null) {
            // The message is then not acked.
            throw new IllegalArgumentException("Message has no " + MESSAGE_TYPE_HEADER + " header");
        }
        // The Java client decodes an AMQP string header as a LongString (whose toString() decodes the
        // UTF-8 bytes), whoever published it (Java client or the management HTTP API used by
        // scripts/publish-test-message.sh). String.valueOf also covers a plain String, so the handler
        // doesn't depend on that client detail.
        return String.valueOf(messageType);
    }
}
