package nl.pitstop.notificationservice.events;

/** The vehicle data nested in a message ({@code vehicleInfo} on the wire). */
public record VehicleInfo(String licenseNumber, String brand, String type) {
}
