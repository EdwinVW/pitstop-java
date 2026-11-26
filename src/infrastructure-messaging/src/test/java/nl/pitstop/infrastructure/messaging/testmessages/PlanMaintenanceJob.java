package nl.pitstop.infrastructure.messaging.testmessages;

import java.time.LocalDateTime;
import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Command;

public record PlanMaintenanceJob(UUID messageId, String messageType, UUID jobId, LocalDateTime startTime,
        LocalDateTime endTime, CustomerInfo customerInfo, VehicleInfo vehicleInfo, String description)
        implements Command {

    public PlanMaintenanceJob(UUID messageId, UUID jobId, LocalDateTime startTime, LocalDateTime endTime,
            CustomerInfo customerInfo, VehicleInfo vehicleInfo, String description) {
        this(messageId, PlanMaintenanceJob.class.getSimpleName(), jobId, startTime, endTime, customerInfo,
                vehicleInfo, description);
    }
}
