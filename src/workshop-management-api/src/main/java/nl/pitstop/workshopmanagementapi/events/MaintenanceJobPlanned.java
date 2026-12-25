package nl.pitstop.workshopmanagementapi.events;

import java.time.LocalDateTime;
import java.util.UUID;

import nl.pitstop.workshopmanagementapi.commands.PlanMaintenanceJob;
import nl.pitstop.workshopmanagementapi.domain.valueobjects.LicenseNumber;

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

    /**
     * Maps the command to the event, with a new message id. The license number goes through {@link LicenseNumber},
     * so the event always carries it in upper case.
     *
     * @throws nl.pitstop.workshopmanagementapi.domain.exceptions.InvalidValueException when the license number is
     *                                                                                  invalid
     */
    public static MaintenanceJobPlanned createFrom(PlanMaintenanceJob source) {
        VehicleInfo vehicleInfo = source.vehicleInfo();
        VehicleInfo normalizedVehicleInfo = new VehicleInfo(LicenseNumber.create(vehicleInfo.licenseNumber()).value(),
                vehicleInfo.brand(), vehicleInfo.type());
        return new MaintenanceJobPlanned(UUID.randomUUID(), source.jobId(), source.startTime(), source.endTime(),
                source.customerInfo(), normalizedVehicleInfo, source.description());
    }
}
