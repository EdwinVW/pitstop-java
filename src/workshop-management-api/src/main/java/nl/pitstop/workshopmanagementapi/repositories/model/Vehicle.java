package nl.pitstop.workshopmanagementapi.repositories.model;

/**
 * A vehicle as replicated into the {@code WorkshopManagement} read database by the EventHandler; returned as
 * is by {@code /api/refdata/vehicles}. Unlike the {@code VehicleDto} of the planning (known issue Q4), the
 * {@code ownerId} is filled here.
 */
public record Vehicle(String licenseNumber, String brand, String type, String ownerId) {
}
