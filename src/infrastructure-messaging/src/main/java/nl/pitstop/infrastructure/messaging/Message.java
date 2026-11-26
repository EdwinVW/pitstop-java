package nl.pitstop.infrastructure.messaging;

import java.util.UUID;

/**
 * Base contract of every message (command or event) exchanged by the Pitstop services.
 *
 * <p>Concrete messages are records that declare {@code messageId} and {@code messageType} as their
 * first two components, plus a convenience constructor that fills {@code messageType} with the
 * simple class name. Records cannot extend a base class, which is why this is an interface.
 */
public interface Message {

    /** Unique id of this message. */
    UUID messageId();

    /** Name of the message type, e.g. {@code CustomerRegistered}; also sent as the {@code MessageType} header. */
    String messageType();
}
