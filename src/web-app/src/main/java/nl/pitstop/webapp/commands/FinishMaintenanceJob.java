package nl.pitstop.webapp.commands;

import java.time.LocalDateTime;
import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Command;

/**
 * Body of {@code PUT /api/workshopplanning/{planningDate}/jobs/{jobId}/finish} (WorkshopManagementAPI).
 * Wire format: {@code contracts/samples/commands/FinishMaintenanceJob.json}. The times are the actual ones.
 */
public record FinishMaintenanceJob(
        UUID messageId,
        String messageType,
        UUID jobId,
        LocalDateTime startTime,
        LocalDateTime endTime,
        String notes) implements Command {

    /** Convenience constructor that fills {@code messageType} with the class name. */
    public FinishMaintenanceJob(UUID messageId, UUID jobId, LocalDateTime startTime, LocalDateTime endTime,
            String notes) {
        this(messageId, FinishMaintenanceJob.class.getSimpleName(), jobId, startTime, endTime, notes);
    }
}
