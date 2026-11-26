package nl.pitstop.workshopmanagementeventhandler.events;

import java.time.LocalDateTime;
import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Event;

/**
 * Consumed from the WorkshopManagementAPI. {@code CustomerInfo} and {@code VehicleInfo} are named nested
 * objects on the wire (ADR-0010).
 */
public record MaintenanceJobPlanned(
        UUID messageId,
        String messageType,
        UUID jobId,
        LocalDateTime startTime,
        LocalDateTime endTime,
        CustomerInfo customerInfo,
        VehicleInfo vehicleInfo,
        String description) implements Event {

    /** Convenience constructor that fills {@code messageType} with the class name. */
    public MaintenanceJobPlanned(UUID messageId, UUID jobId, LocalDateTime startTime, LocalDateTime endTime,
            CustomerInfo customerInfo, VehicleInfo vehicleInfo, String description) {
        this(messageId, MaintenanceJobPlanned.class.getSimpleName(), jobId, startTime, endTime,
                customerInfo, vehicleInfo, description);
    }

    /** The customer of the job, as known by the WorkshopManagementAPI. */
    public record CustomerInfo(String id, String name, String telephoneNumber) {
    }

    /** The vehicle of the job, as known by the WorkshopManagementAPI. */
    public record VehicleInfo(String licenseNumber, String brand, String type) {
    }
}
