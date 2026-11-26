package nl.pitstop.workshopmanagementapi.dtos;

import nl.pitstop.workshopmanagementapi.domain.entities.Vehicle;

/**
 * The vehicle of a maintenance job in the API responses.
 *
 * @param ownerId always {@code null} (known issue Q4, see {@link #createFrom})
 */
public record VehicleDto(String licenseNumber, String brand, String type, String ownerId) {

    /** Maps a vehicle of the domain onto the DTO. */
    public static VehicleDto createFrom(Vehicle source) {
        // Known issue (Q4): the mapper does not copy the owner id, so it is always null in the responses.
        return new VehicleDto(source.getId().value(), source.getBrand(), source.getType(), null);
    }
}
