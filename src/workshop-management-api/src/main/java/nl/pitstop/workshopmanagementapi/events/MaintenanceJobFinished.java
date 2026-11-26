package nl.pitstop.workshopmanagementapi.events;

import java.time.LocalDateTime;
import java.util.UUID;

import nl.pitstop.workshopmanagementapi.commands.FinishMaintenanceJob;

/**
 * A maintenance job was finished.
 *
 * @param startTime the actual start
 * @param endTime   the actual end
 * @param notes     the mechanic's notes
 */
public record MaintenanceJobFinished(UUID messageId, String messageType, UUID jobId, LocalDateTime startTime,
        LocalDateTime endTime, String notes) implements WorkshopPlanningEvent {

    /** Creates the event with {@code messageType} set to the simple class name. */
    public MaintenanceJobFinished(UUID messageId, UUID jobId, LocalDateTime startTime, LocalDateTime endTime,
            String notes) {
        this(messageId, MaintenanceJobFinished.class.getSimpleName(), jobId, startTime, endTime, notes);
    }

    /** Maps the command to the event, with a new message id. */
    public static MaintenanceJobFinished createFrom(FinishMaintenanceJob source) {
        return new MaintenanceJobFinished(UUID.randomUUID(), source.jobId(), source.startTime(), source.endTime(),
                source.notes());
    }
}
