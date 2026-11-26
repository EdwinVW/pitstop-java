package nl.pitstop.workshopmanagementapi.events;

import java.time.LocalDateTime;
import java.util.UUID;

import nl.pitstop.workshopmanagementapi.commands.PlanMaintenanceJob;

/**
 * A maintenance job was planned.
 *
 * @param startTime the planned start
 * @param endTime   the planned end
 */
public record MaintenanceJobPlanned(UUID messageId, String messageType, UUID jobId, LocalDateTime startTime,
        LocalDateTime endTime, CustomerInfo customerInfo, VehicleInfo vehicleInfo, String description)
        implements WorkshopPlanningEvent {

    /** Creates the event with {@code messageType} set to the simple class name. */
    public MaintenanceJobPlanned(UUID messageId, UUID jobId, LocalDateTime startTime, LocalDateTime endTime,
            CustomerInfo customerInfo, VehicleInfo vehicleInfo, String description) {
        this(messageId, MaintenanceJobPlanned.class.getSimpleName(), jobId, startTime, endTime, customerInfo,
                vehicleInfo, description);
    }

    /** Maps the command to the event, with a new message id. */
    public static MaintenanceJobPlanned createFrom(PlanMaintenanceJob source) {
        return new MaintenanceJobPlanned(UUID.randomUUID(), source.jobId(), source.startTime(), source.endTime(),
                source.customerInfo(), source.vehicleInfo(), source.description());
    }
}
