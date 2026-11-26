package nl.pitstop.webapp.viewmodels;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import nl.pitstop.webapp.models.Vehicle;

/**
 * Model of the "register vehicle" form; bound from {@code Vehicle.LicenseNumber}, ... and
 * {@code SelectedCustomerId}. {@code customers} (the owner list) is not posted back.
 */
public class VehicleManagementNewViewModel {

    @Valid
    private Vehicle vehicle;

    private List<SelectListItem> customers;

    @NotNull(message = "Owner is required")
    private String selectedCustomerId;

    public Vehicle getVehicle() {
        return vehicle;
    }

    public void setVehicle(Vehicle vehicle) {
        this.vehicle = vehicle;
    }

    public List<SelectListItem> getCustomers() {
        return customers;
    }

    public void setCustomers(List<SelectListItem> customers) {
        this.customers = customers;
    }

    public String getSelectedCustomerId() {
        return selectedCustomerId;
    }

    public void setSelectedCustomerId(String selectedCustomerId) {
        this.selectedCustomerId = selectedCustomerId;
    }
}
