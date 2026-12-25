package nl.pitstop.vehiclemanagementapi.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import nl.pitstop.vehiclemanagementapi.commands.RegisterVehicle;
import org.springframework.data.domain.Persistable;

/**
 * A vehicle of a customer; the JPA entity for table {@code Vehicle} (see {@code V1__initial.sql}).
 *
 * <p>The API returns this entity as-is (no separate DTO), so its JSON shape is the
 * response body of the GET and POST endpoints: {@code licenseNumber, brand, type, ownerId}.
 * {@code ownerId} is filled from the command.
 *
 * <p>Table and column names are explicit and PascalCase, and {@code PhysicalNamingStrategyStandardImpl}
 * (application.yml) keeps Hibernate from turning them into snake_case. Hibernate doesn't quote them, so
 * PostgreSQL folds them to the lowercase names of the schema ({@code vehicle}, {@code licensenumber}).
 */
@Entity
@Table(name = "Vehicle")
public class Vehicle implements Persistable<String> {

    @Id
    @Column(name = "LicenseNumber", length = 450)
    private String licenseNumber;

    @Column(name = "Brand")
    private String brand;

    @Column(name = "Type")
    private String type;

    @Column(name = "OwnerId")
    private String ownerId;

    /*
     * Why Persistable: the license number (the key) is assigned by the client, so Spring Data's save()
     * would treat every vehicle as existing and call merge(), which silently UPDATES a vehicle with a
     * duplicate license number. This flag makes save() call persist() for new instances, so a duplicate
     * fails with a primary-key violation (and the controller returns 500). It is reset after loading or storing the entity.
     */
    @Transient
    private boolean isNew = true;

    /** Required by JPA. */
    protected Vehicle() {
    }

    public Vehicle(String licenseNumber, String brand, String type, String ownerId) {
        this.licenseNumber = licenseNumber;
        this.brand = brand;
        this.type = type;
        this.ownerId = ownerId;
    }

    /** Maps the {@code RegisterVehicle} command onto a new vehicle. */
    public static Vehicle createFrom(RegisterVehicle command) {
        return new Vehicle(
                command.licenseNumber(),
                command.brand(),
                command.type(),
                command.ownerId());
    }

    // Persistable: hidden from the JSON, because these are not properties of a vehicle.

    @Override
    @JsonIgnore
    public String getId() {
        return licenseNumber;
    }

    @Override
    @JsonIgnore
    public boolean isNew() {
        return isNew;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        this.isNew = false;
    }

    public String getLicenseNumber() {
        return licenseNumber;
    }

    public void setLicenseNumber(String licenseNumber) {
        this.licenseNumber = licenseNumber;
    }

    public String getBrand() {
        return brand;
    }

    public void setBrand(String brand) {
        this.brand = brand;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(String ownerId) {
        this.ownerId = ownerId;
    }
}
