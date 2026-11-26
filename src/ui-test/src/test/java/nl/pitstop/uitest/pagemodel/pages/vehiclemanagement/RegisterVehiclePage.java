package nl.pitstop.uitest.pagemodel.pages.vehiclemanagement;

import com.microsoft.playwright.options.SelectOption;
import nl.pitstop.uitest.pagemodel.PitstopApp;
import nl.pitstop.uitest.pagemodel.pages.PitstopPage;

/** Represents the RegisterVehicle page. */
public class RegisterVehiclePage extends PitstopPage {

    public RegisterVehiclePage(PitstopApp pitstop) {
        super("Vehicle Management - register vehicle", pitstop);
    }

    public RegisterVehiclePage fillVehicleDetails(String licenseNumber, String brand, String type, String owner) {
        getPage().fill("[name=\"Vehicle.LicenseNumber\"]", licenseNumber);
        getPage().fill("[name=\"Vehicle.Brand\"]", brand);
        getPage().fill("[name=\"Vehicle.Type\"]", type);
        // The owner is selected by its label (the customer's name); the option value is the customer id.
        getPage().selectOption("#SelectedCustomerId", new SelectOption().setLabel(owner));
        return this;
    }

    public VehicleManagementPage submit() {
        getPage().click("#SubmitButton");
        return new VehicleManagementPage(getPitstop());
    }

    public VehicleManagementPage cancel() {
        getPage().click("#CancelButton");
        return new VehicleManagementPage(getPitstop());
    }
}
