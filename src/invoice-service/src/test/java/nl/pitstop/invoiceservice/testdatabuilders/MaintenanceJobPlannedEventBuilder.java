package nl.pitstop.invoiceservice.testdatabuilders;

import java.util.UUID;

import nl.pitstop.invoiceservice.events.CustomerInfo;
import nl.pitstop.invoiceservice.events.MaintenanceJobPlanned;
import nl.pitstop.invoiceservice.events.VehicleInfo;
import nl.pitstop.invoiceservice.testutils.TestDataPrimitives;

/**
 * Builds a {@link MaintenanceJobPlanned} event.
 */
public class MaintenanceJobPlannedEventBuilder {

    private String jobId;
    private String customerId;
    private String customerName;
    private String customerTelephoneNumber;
    private String licenseNumber;
    private String vehicleBrand;
    private String vehicleType;
    private String description;

    public MaintenanceJobPlannedEventBuilder() {
        setDefaults();
    }

    public String getJobId() {
        return jobId;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public String getCustomerTelephoneNumber() {
        return customerTelephoneNumber;
    }

    public String getLicenseNumber() {
        return licenseNumber;
    }

    public String getVehicleBrand() {
        return vehicleBrand;
    }

    public String getVehicleType() {
        return vehicleType;
    }

    public String getDescription() {
        return description;
    }

    public MaintenanceJobPlannedEventBuilder withJobId(String jobId) {
        this.jobId = jobId;
        return this;
    }

    public MaintenanceJobPlannedEventBuilder withCustomerId(String customerId) {
        this.customerId = customerId;
        return this;
    }

    public MaintenanceJobPlannedEventBuilder withCustomerName(String name) {
        this.customerName = name;
        return this;
    }

    public MaintenanceJobPlannedEventBuilder withLicenseNumber(String licenseNumber) {
        this.licenseNumber = licenseNumber;
        return this;
    }

    public MaintenanceJobPlannedEventBuilder withDescription(String description) {
        this.description = description;
        return this;
    }

    public MaintenanceJobPlanned build() {
        return new MaintenanceJobPlanned(
                UUID.randomUUID(),
                jobId,
                new CustomerInfo(customerId, customerName, customerTelephoneNumber),
                new VehicleInfo(licenseNumber, vehicleBrand, vehicleType),
                description);
    }

    private void setDefaults() {
        jobId = TestDataPrimitives.randomGuid();
        customerId = TestDataPrimitives.randomGuid();
        customerName = TestDataPrimitives.randomName();
        customerTelephoneNumber = TestDataPrimitives.randomPhoneNumber();
        licenseNumber = TestDataPrimitives.generateRandomLicenseNumber();
        TestDataPrimitives.CarType car = TestDataPrimitives.randomCar();
        vehicleBrand = car.brand();
        vehicleType = car.model();
        description = TestDataPrimitives.randomDescription();
    }
}
