package nl.pitstop.workshopmanagementapi.events;

/**
 * The vehicle of a maintenance job, as sent in {@link MaintenanceJobPlanned} and the
 * {@code PlanMaintenanceJob} command: a named nested object on the wire ({@code vehicleInfo}).
 */
public record VehicleInfo(String licenseNumber, String brand, String type) {
}
