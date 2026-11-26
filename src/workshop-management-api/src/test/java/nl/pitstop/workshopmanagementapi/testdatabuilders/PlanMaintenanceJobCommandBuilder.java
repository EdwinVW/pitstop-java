package nl.pitstop.workshopmanagementapi.testdatabuilders;

import java.util.UUID;

import nl.pitstop.workshopmanagementapi.commands.PlanMaintenanceJob;
import nl.pitstop.workshopmanagementapi.domain.entities.Customer;
import nl.pitstop.workshopmanagementapi.domain.entities.MaintenanceJob;
import nl.pitstop.workshopmanagementapi.domain.entities.Vehicle;
import nl.pitstop.workshopmanagementapi.events.CustomerInfo;
import nl.pitstop.workshopmanagementapi.events.VehicleInfo;

public class PlanMaintenanceJobCommandBuilder {

    private MaintenanceJobBuilder maintenanceJobBuilder;
    private CustomerBuilder customerBuilder;
    private VehicleBuilder vehicleBuilder;

    public PlanMaintenanceJobCommandBuilder() {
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

    public PlanMaintenanceJobCommandBuilder withMaintenanceJobBuilder(MaintenanceJobBuilder maintenanceJobBuilder) {
        this.maintenanceJobBuilder = maintenanceJobBuilder;
        return this;
    }

    public PlanMaintenanceJobCommandBuilder withVehicleBuilder(VehicleBuilder vehicleBuilder) {
        this.vehicleBuilder = vehicleBuilder;
        return this;
    }

    public PlanMaintenanceJob build() {
        Customer customer = customerBuilder
                .build();

        Vehicle vehicle = vehicleBuilder
                .withOwnerId(customer.getId())
                .build();

        MaintenanceJob job = maintenanceJobBuilder
                .withCustomer(customer)
                .withVehicle(vehicle)
                .build();

        return new PlanMaintenanceJob(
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
