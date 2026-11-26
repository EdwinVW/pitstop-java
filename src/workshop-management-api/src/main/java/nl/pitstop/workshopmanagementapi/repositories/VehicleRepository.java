package nl.pitstop.workshopmanagementapi.repositories;

import java.util.List;

import nl.pitstop.workshopmanagementapi.repositories.model.Vehicle;

/** Read access to the vehicles in the {@code WorkshopManagement} read database. */
public interface VehicleRepository {

    List<Vehicle> getVehicles();

    /** @return the vehicle, or {@code null} when it does not exist */
    Vehicle getVehicle(String licenseNumber);
}
