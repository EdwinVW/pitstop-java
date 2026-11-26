package nl.pitstop.webapp.viewmodels;

import nl.pitstop.webapp.models.Vehicle;

/** Model of the vehicle details page: the vehicle and the name of its owner. */
public record VehicleManagementDetailsViewModel(Vehicle vehicle, String owner) {
}
