package nl.pitstop.workshopmanagementeventhandler.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import nl.pitstop.workshopmanagementeventhandler.events.MaintenanceJobPlanned;
import nl.pitstop.workshopmanagementeventhandler.events.VehicleRegistered;

/** A vehicle in the WorkshopManagement read model (table {@code Vehicle}). */
@Entity
@Table(name = "Vehicle")
public class Vehicle extends AssignedIdEntity<String> {

    @Id
    @Column(name = "LicenseNumber")
    private String licenseNumber;

    @Column(name = "Brand")
    private String brand;

    @Column(name = "Type")
    private String type;

    // A plain column, not a foreign key to Customer.
    @Column(name = "OwnerId")
    private String ownerId;

    /** For JPA. */
    protected Vehicle() {
    }

    public Vehicle(String licenseNumber, String brand, String type, String ownerId) {
        this.licenseNumber = licenseNumber;
        this.brand = brand;
        this.type = type;
        this.ownerId = ownerId;
    }

    public static Vehicle createFrom(VehicleRegistered event) {
        return new Vehicle(event.licenseNumber(), event.brand(), event.type(), event.ownerId());
    }

    /** A vehicle that is not known yet when its first maintenance job is planned; owned by the job's customer. */
    public static Vehicle createFrom(MaintenanceJobPlanned.VehicleInfo vehicleInfo, String ownerId) {
        return new Vehicle(vehicleInfo.licenseNumber(), vehicleInfo.brand(), vehicleInfo.type(), ownerId);
    }

    @Override
    public String getId() {
        return licenseNumber;
    }

    public String getLicenseNumber() {
        return licenseNumber;
    }

    public String getBrand() {
        return brand;
    }

    public String getType() {
        return type;
    }

    public String getOwnerId() {
        return ownerId;
    }
}
