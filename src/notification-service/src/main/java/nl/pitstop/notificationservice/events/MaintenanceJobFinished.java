package nl.pitstop.notificationservice.events;

import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Event;

/**
 * Only {@code jobId} is needed here; start/end time and notes on the wire are ignored.
 * {@code jobId} is a {@code String} (not a {@code UUID}): it is only compared with the stored job ids.
 */
public record MaintenanceJobFinished(UUID messageId, String messageType, String jobId) implements Event {

    public MaintenanceJobFinished(UUID messageId, String jobId) {
        this(messageId, MaintenanceJobFinished.class.getSimpleName(), jobId);
    }
}
