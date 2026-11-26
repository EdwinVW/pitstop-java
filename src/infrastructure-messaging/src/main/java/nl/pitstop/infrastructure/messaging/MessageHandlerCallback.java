package nl.pitstop.infrastructure.messaging;

/** Implemented by the component that processes the messages a {@link MessageHandler} receives. */
@FunctionalInterface
public interface MessageHandlerCallback {

    /**
     * Handle a received message.
     *
     * @param messageType the value of the {@code MessageType} header
     * @param body        the message body (UTF-8 JSON)
     * @return {@code true} when the message was handled and may be acknowledged; with {@code false} the
     *         message is neither acked nor nacked (known issue Q13)
     * @throws Exception any exception is logged by the handler; the message is then not acknowledged
     */
    boolean handleMessage(String messageType, String body) throws Exception;
}
