package nl.pitstop.workshopmanagementeventhandler.events;

import java.time.LocalDateTime;
import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Event;

/** Consumed from the WorkshopManagementAPI; {@code startTime}/{@code endTime} are the actual times. */
public record MaintenanceJobFinished(
        UUID messageId,
        String messageType,
        UUID jobId,
        LocalDateTime startTime,
        LocalDateTime endTime,
        String notes) implements Event {

    /** Convenience constructor that fills {@code messageType} with the class name. */
    public MaintenanceJobFinished(UUID messageId, UUID jobId, LocalDateTime startTime, LocalDateTime endTime,
            String notes) {
        this(messageId, MaintenanceJobFinished.class.getSimpleName(), jobId, startTime, endTime, notes);
    }
}
