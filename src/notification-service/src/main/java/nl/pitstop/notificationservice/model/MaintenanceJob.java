package nl.pitstop.notificationservice.model;

import java.time.LocalDateTime;

import nl.pitstop.notificationservice.events.MaintenanceJobPlanned;

/** A planned maintenance job the customer still has to be reminded of. */
public record MaintenanceJob(String jobId, String licenseNumber, String customerId, LocalDateTime startTime,
        String description) {

    public static MaintenanceJob createFrom(MaintenanceJobPlanned source) {
        return new MaintenanceJob(
                source.jobId().toString(),
                source.vehicleInfo().licenseNumber(),
                source.customerInfo().id(),
                source.startTime(),
                source.description());
    }
}
