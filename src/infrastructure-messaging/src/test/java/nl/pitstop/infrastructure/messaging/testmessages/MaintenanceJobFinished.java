package nl.pitstop.infrastructure.messaging.testmessages;

import java.time.LocalDateTime;
import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Event;

public record MaintenanceJobFinished(UUID messageId, String messageType, UUID jobId, LocalDateTime startTime,
        LocalDateTime endTime, String notes) implements Event {

    public MaintenanceJobFinished(UUID messageId, UUID jobId, LocalDateTime startTime, LocalDateTime endTime,
            String notes) {
        this(messageId, MaintenanceJobFinished.class.getSimpleName(), jobId, startTime, endTime, notes);
    }
}
