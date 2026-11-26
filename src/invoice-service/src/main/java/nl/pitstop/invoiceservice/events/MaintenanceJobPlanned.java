package nl.pitstop.invoiceservice.events;

import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Event;

/**
 * The fields of {@code MaintenanceJobPlanned} this service needs; the planned start and end time on the wire
 * are ignored (the invoice uses the actual times from {@code MaintenanceJobFinished}).
 * {@code jobId} is a {@code String} (not a {@code UUID}), because it is stored in a {@code varchar} column.
 */
public record MaintenanceJobPlanned(UUID messageId, String messageType, String jobId, CustomerInfo customerInfo,
        VehicleInfo vehicleInfo, String description) implements Event {

    public MaintenanceJobPlanned(UUID messageId, String jobId, CustomerInfo customerInfo, VehicleInfo vehicleInfo,
            String description) {
        this(messageId, MaintenanceJobPlanned.class.getSimpleName(), jobId, customerInfo, vehicleInfo, description);
    }
}
