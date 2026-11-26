package nl.pitstop.webapp.viewmodels;

import java.util.List;

import nl.pitstop.webapp.models.Vehicle;

/** Model of the vehicle overview. */
public record VehicleManagementViewModel(List<Vehicle> vehicles) {
}
