package nl.pitstop.infrastructure.messaging;

/** Publishes messages to the message broker. */
public interface MessagePublisher {

    /**
     * Publish a message.
     *
     * @param messageType type of the message; sent as the {@code MessageType} header
     * @param message     the message to publish; serialized to JSON with {@link MessageSerializer}
     * @param routingKey  the routing key to use (RabbitMQ specific; Pitstop always uses {@code ""})
     */
    void publishMessage(String messageType, Object message, String routingKey);
}
