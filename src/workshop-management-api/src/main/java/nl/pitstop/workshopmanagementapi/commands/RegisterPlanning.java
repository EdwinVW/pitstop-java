package nl.pitstop.workshopmanagementapi.commands;

import java.time.LocalDateTime;
import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Command;

/**
 * Register the planning of a day.
 *
 * <p>Known issue (Q6): the command exists, but no endpoint accepts it: a planning is created
 * implicitly when the first job of a day is planned.
 */
public record RegisterPlanning(UUID messageId, String messageType, LocalDateTime planningDate) implements Command {

    /** Creates the command with {@code messageType} set to the simple class name. */
    public RegisterPlanning(UUID messageId, LocalDateTime planningDate) {
        this(messageId, RegisterPlanning.class.getSimpleName(), planningDate);
    }
}
