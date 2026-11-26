package nl.pitstop.workshopmanagementapi.testdatabuilders;

import nl.pitstop.workshopmanagementapi.domain.entities.Vehicle;
import nl.pitstop.workshopmanagementapi.domain.valueobjects.LicenseNumber;
import nl.pitstop.workshopmanagementapi.testutils.TestDataPrimitives;

public class VehicleBuilder {

    private LicenseNumber licenseNumber;
    private String brand;
    private String type;
    private String ownerId;

    public VehicleBuilder() {
        setDefaults();
    }

    public LicenseNumber getLicenseNumber() {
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

    public VehicleBuilder withLicenseNumber(String licenseNumber) {
        this.licenseNumber = LicenseNumber.create(licenseNumber);
        return this;
    }

    public VehicleBuilder withRandomLicenseNumber() {
        licenseNumber = LicenseNumber.create(TestDataPrimitives.generateRandomLicenseNumber());
        return this;
    }

    public VehicleBuilder withBrand(String brand) {
        this.brand = brand;
        return this;
    }

    public VehicleBuilder withType(String type) {
        this.type = type;
        return this;
    }

    public VehicleBuilder withOwnerId(String ownerId) {
        this.ownerId = ownerId;
        return this;
    }

    public Vehicle build() {
        if (ownerId == null || ownerId.isEmpty()) {
            throw new IllegalStateException("You must specify an owner id using the 'WithOwnerId' method.");
        }
        return new Vehicle(licenseNumber, brand, type, ownerId);
    }

    private void setDefaults() {
        licenseNumber = LicenseNumber.create(TestDataPrimitives.generateRandomLicenseNumber());
        TestDataPrimitives.CarType car = TestDataPrimitives.randomCar();
        brand = car.brand();
        type = car.model();
    }
}
