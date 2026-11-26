package nl.pitstop.workshopmanagementapi.testdatabuilders;

import java.time.LocalDateTime;
import java.util.UUID;

import nl.pitstop.workshopmanagementapi.domain.entities.Customer;
import nl.pitstop.workshopmanagementapi.domain.entities.MaintenanceJob;
import nl.pitstop.workshopmanagementapi.domain.entities.Vehicle;
import nl.pitstop.workshopmanagementapi.events.CustomerInfo;
import nl.pitstop.workshopmanagementapi.events.MaintenanceJobPlanned;
import nl.pitstop.workshopmanagementapi.events.VehicleInfo;

public class MaintenanceJobPlannedEventBuilder {

    private MaintenanceJobBuilder maintenanceJobBuilder;
    private CustomerBuilder customerBuilder;
    private VehicleBuilder vehicleBuilder;

    public MaintenanceJobPlannedEventBuilder() {
        setDefaults();
    }

    public MaintenanceJobBuilder getMaintenanceJobBuilder() {
        return maintenanceJobBuilder;
    }

    public CustomerBuilder getCustomerBuilder() {
        return customerBuilder;
    }

    public VehicleBuilder getVehicleBuilder() {
        return vehicleBuilder;
    }

    public MaintenanceJobPlannedEventBuilder withJobId(UUID jobId) {
        maintenanceJobBuilder.withJobId(jobId);
        return this;
    }

    public MaintenanceJobPlannedEventBuilder withStartTime(LocalDateTime startTime) {
        maintenanceJobBuilder.withStartTime(startTime);
        return this;
    }

    public MaintenanceJobPlannedEventBuilder withEndTime(LocalDateTime endTime) {
        maintenanceJobBuilder.withEndTime(endTime);
        return this;
    }

    public MaintenanceJobPlanned build() {
        Customer customer = customerBuilder
                .build();

        Vehicle vehicle = vehicleBuilder
                .withOwnerId(customer.getId())
                .build();

        MaintenanceJob job = maintenanceJobBuilder
                .withCustomer(customer)
                .withVehicle(vehicle)
                .build();

        return new MaintenanceJobPlanned(
                UUID.randomUUID(), job.getId(), job.getPlannedTimeslot().startTime(), job.getPlannedTimeslot().endTime(),
                new CustomerInfo(customer.getId(), customer.getName(), customer.getTelephoneNumber()),
                new VehicleInfo(vehicle.getId().value(), vehicle.getBrand(), vehicle.getType()),
                job.getDescription());
    }

    private void setDefaults() {
        customerBuilder = new CustomerBuilder();
        vehicleBuilder = new VehicleBuilder();
        maintenanceJobBuilder = new MaintenanceJobBuilder();
    }
}
