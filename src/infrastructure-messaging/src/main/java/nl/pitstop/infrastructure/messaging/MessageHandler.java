package nl.pitstop.infrastructure.messaging;

/** Receives messages from the message broker and hands them to a {@link MessageHandlerCallback}. */
public interface MessageHandler {

    /** Connect to the broker and start delivering messages to the callback. */
    void start(MessageHandlerCallback callback);

    /** Stop receiving messages and close the connection to the broker. */
    void stop();
}
