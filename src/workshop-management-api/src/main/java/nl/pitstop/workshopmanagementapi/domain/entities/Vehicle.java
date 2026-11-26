package nl.pitstop.workshopmanagementapi.domain.entities;

import nl.pitstop.workshopmanagementapi.domain.core.Entity;
import nl.pitstop.workshopmanagementapi.domain.valueobjects.LicenseNumber;

/** The vehicle of a maintenance job, as known within the workshop planning. The id is the license number. */
public class Vehicle extends Entity<LicenseNumber> {

    private final String brand;
    private final String type;
    private final String ownerId;

    public Vehicle(LicenseNumber licenseNumber, String brand, String type, String ownerId) {
        super(licenseNumber);
        this.brand = brand;
        this.type = type;
        this.ownerId = ownerId;
    }

    public String getBrand() {
        return brand;
    }

    public String getType() {
        return type;
    }

    /** The customer id of the owner. */
    public String getOwnerId() {
        return ownerId;
    }
}
