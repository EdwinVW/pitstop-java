package nl.pitstop.infrastructure.messaging.testmessages;

/** The vehicle data nested in a message ({@code vehicleInfo} on the wire). */
public record VehicleInfo(String licenseNumber, String brand, String type) {
}
