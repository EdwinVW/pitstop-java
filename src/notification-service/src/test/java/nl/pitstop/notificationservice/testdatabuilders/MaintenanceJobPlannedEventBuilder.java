package nl.pitstop.notificationservice.testdatabuilders;

import java.time.LocalDateTime;
import java.util.UUID;

import nl.pitstop.notificationservice.events.CustomerInfo;
import nl.pitstop.notificationservice.events.MaintenanceJobPlanned;
import nl.pitstop.notificationservice.events.VehicleInfo;
import nl.pitstop.notificationservice.testutils.TestDataPrimitives;

public class MaintenanceJobPlannedEventBuilder {

    private UUID jobId;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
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

    public UUID getJobId() {
        return jobId;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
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

    public MaintenanceJobPlannedEventBuilder withJobId(UUID jobId) {
        this.jobId = jobId;
        return this;
    }

    public MaintenanceJobPlannedEventBuilder withStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
        return this;
    }

    public MaintenanceJobPlannedEventBuilder withEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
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
                startTime,
                endTime,
                new CustomerInfo(customerId, customerName, customerTelephoneNumber),
                new VehicleInfo(licenseNumber, vehicleBrand, vehicleType),
                description);
    }

    private void setDefaults() {
        jobId = UUID.randomUUID();
        TestDataPrimitives.Timeslot timeslot = TestDataPrimitives.randomTimeslot();
        startTime = timeslot.start();
        endTime = timeslot.end();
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
