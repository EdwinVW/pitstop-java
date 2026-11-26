package nl.pitstop.workshopmanagementapi.testdatabuilders;

import java.time.LocalDateTime;
import java.util.UUID;

import nl.pitstop.workshopmanagementapi.domain.entities.Customer;
import nl.pitstop.workshopmanagementapi.domain.entities.MaintenanceJob;
import nl.pitstop.workshopmanagementapi.domain.entities.Vehicle;
import nl.pitstop.workshopmanagementapi.domain.valueobjects.Timeslot;
import nl.pitstop.workshopmanagementapi.testutils.TestDataPrimitives;

public class MaintenanceJobBuilder {

    private UUID jobId;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String description;
    private String status;
    private CustomerBuilder customerBuilder;
    private VehicleBuilder vehicleBuilder;

    public MaintenanceJobBuilder() {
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

    public String getDescription() {
        return description;
    }

    public String getStatus() {
        return status;
    }

    public CustomerBuilder getCustomerBuilder() {
        return customerBuilder;
    }

    public VehicleBuilder getVehicleBuilder() {
        return vehicleBuilder;
    }

    public MaintenanceJobBuilder withJobId(UUID id) {
        this.jobId = id;
        return this;
    }

    public MaintenanceJobBuilder withStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
        return this;
    }

    public MaintenanceJobBuilder withEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
        return this;
    }

    /** Unused (the status is derived from the actual timeslot). */
    public MaintenanceJobBuilder withStatus(String status) {
        this.status = status;
        return this;
    }

    public MaintenanceJobBuilder withCustomer(Customer customer) {
        customerBuilder
                .withId(customer.getId())
                .withName(customer.getName())
                .withTelephoneNumber(customer.getTelephoneNumber());

        vehicleBuilder.withOwnerId(customer.getId());

        return this;
    }

    public MaintenanceJobBuilder withVehicle(Vehicle vehicle) {
        vehicleBuilder
                .withLicenseNumber(vehicle.getId().value())
                .withBrand(vehicle.getBrand())
                .withType(vehicle.getType())
                .withOwnerId(vehicle.getOwnerId());

        return this;
    }

    public MaintenanceJob build() {
        if (customerBuilder == null) {
            throw new IllegalStateException("You must specify a customerbuilder using the 'WithCustomerBuilder' method.");
        }

        if (vehicleBuilder == null) {
            throw new IllegalStateException("You must specify a vehiclebuilder using the 'WithVehicleBuilder' method.");
        }

        Customer customer = customerBuilder.build();
        Vehicle vehicle = vehicleBuilder.build();

        MaintenanceJob job = new MaintenanceJob(jobId);
        Timeslot plannedTimeslot = Timeslot.create(startTime, endTime);
        job.plan(plannedTimeslot, vehicle, customer, description);
        return job;
    }

    private void setDefaults() {
        jobId = UUID.randomUUID();
        TestDataPrimitives.TimeRange timeslot = TestDataPrimitives.randomTimeslot();
        startTime = timeslot.start();
        endTime = timeslot.end();
        description = TestDataPrimitives.randomDescription();
        customerBuilder = new CustomerBuilder();
        vehicleBuilder = new VehicleBuilder();
        vehicleBuilder.withOwnerId(customerBuilder.getId());
    }
}
