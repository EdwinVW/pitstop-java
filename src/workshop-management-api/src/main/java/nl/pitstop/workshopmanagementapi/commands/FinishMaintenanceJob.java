package nl.pitstop.workshopmanagementapi.commands;

import java.time.LocalDateTime;
import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Command;

/**
 * Finish a planned maintenance job ({@code PUT /api/workshopplanning/{planningDate}/jobs/{jobId}/finish}).
 * The job to finish is {@link #jobId()} from the body, not the one in the route (known issue Q23).
 *
 * @param startTime the actual start
 * @param endTime   the actual end
 * @param notes     the mechanic's notes
 */
public record FinishMaintenanceJob(UUID messageId, String messageType, UUID jobId, LocalDateTime startTime,
        LocalDateTime endTime, String notes) implements Command {

    /** Creates the command with {@code messageType} set to the simple class name. */
    public FinishMaintenanceJob(UUID messageId, UUID jobId, LocalDateTime startTime, LocalDateTime endTime,
            String notes) {
        this(messageId, FinishMaintenanceJob.class.getSimpleName(), jobId, startTime, endTime, notes);
    }
}
