package nl.pitstop.infrastructure.messaging.testmessages;

import java.time.LocalDateTime;
import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Event;

public record MaintenanceJobPlanned(UUID messageId, String messageType, UUID jobId, LocalDateTime startTime,
        LocalDateTime endTime, CustomerInfo customerInfo, VehicleInfo vehicleInfo, String description)
        implements Event {

    public MaintenanceJobPlanned(UUID messageId, UUID jobId, LocalDateTime startTime, LocalDateTime endTime,
            CustomerInfo customerInfo, VehicleInfo vehicleInfo, String description) {
        this(messageId, MaintenanceJobPlanned.class.getSimpleName(), jobId, startTime, endTime, customerInfo,
                vehicleInfo, description);
    }
}
