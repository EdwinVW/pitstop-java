package nl.pitstop.webapp.commands;

import java.time.LocalDateTime;
import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Command;

/**
 * Body of {@code POST /api/workshopplanning/{planningDate}/jobs} (WorkshopManagementAPI).
 * Wire format: {@code contracts/samples/commands/PlanMaintenanceJob.json}. The customer and the vehicle are
 * the named nested objects {@link CustomerInfo} and {@link VehicleInfo} (ADR-0010).
 */
public record PlanMaintenanceJob(
        UUID messageId,
        String messageType,
        UUID jobId,
        LocalDateTime startTime,
        LocalDateTime endTime,
        CustomerInfo customerInfo,
        VehicleInfo vehicleInfo,
        String description) implements Command {

    /** Convenience constructor that fills {@code messageType} with the class name. */
    public PlanMaintenanceJob(UUID messageId, UUID jobId, LocalDateTime startTime, LocalDateTime endTime,
            CustomerInfo customerInfo, VehicleInfo vehicleInfo, String description) {
        this(messageId, PlanMaintenanceJob.class.getSimpleName(), jobId, startTime, endTime, customerInfo,
                vehicleInfo, description);
    }

    /** The customer of the job, as sent to the API: {@code {id, name, telephoneNumber}}. */
    public record CustomerInfo(String id, String name, String telephoneNumber) {
    }

    /** The vehicle of the job, as sent to the API: {@code {licenseNumber, brand, type}}. */
    public record VehicleInfo(String licenseNumber, String brand, String type) {
    }
}
