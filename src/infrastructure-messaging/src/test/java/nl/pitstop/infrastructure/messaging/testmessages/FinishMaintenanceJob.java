package nl.pitstop.infrastructure.messaging.testmessages;

import java.time.LocalDateTime;
import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Command;

public record FinishMaintenanceJob(UUID messageId, String messageType, UUID jobId, LocalDateTime startTime,
        LocalDateTime endTime, String notes) implements Command {

    public FinishMaintenanceJob(UUID messageId, UUID jobId, LocalDateTime startTime, LocalDateTime endTime,
            String notes) {
        this(messageId, FinishMaintenanceJob.class.getSimpleName(), jobId, startTime, endTime, notes);
    }
}
