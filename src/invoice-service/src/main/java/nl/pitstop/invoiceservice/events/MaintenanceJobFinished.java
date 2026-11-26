package nl.pitstop.invoiceservice.events;

import java.time.LocalDateTime;
import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Event;

/**
 * The actual start and end time of a finished job, which the invoice is based on. The notes on the wire are
 * ignored. {@code jobId} is a {@code String}, as stored in the {@code varchar} column.
 */
public record MaintenanceJobFinished(UUID messageId, String messageType, String jobId, LocalDateTime startTime,
        LocalDateTime endTime) implements Event {

    public MaintenanceJobFinished(UUID messageId, String jobId, LocalDateTime startTime, LocalDateTime endTime) {
        this(messageId, MaintenanceJobFinished.class.getSimpleName(), jobId, startTime, endTime);
    }
}
