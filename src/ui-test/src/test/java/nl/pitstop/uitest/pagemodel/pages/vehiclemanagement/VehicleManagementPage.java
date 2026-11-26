package nl.pitstop.uitest.pagemodel.pages.vehiclemanagement;

import nl.pitstop.uitest.pagemodel.PitstopApp;
import nl.pitstop.uitest.pagemodel.pages.PitstopPage;

/** Represents the VehicleManagement page. */
public class VehicleManagementPage extends PitstopPage {

    public VehicleManagementPage(PitstopApp pitstop) {
        super("Vehicle Management - overview", pitstop);
    }

    public RegisterVehiclePage registerVehicle() {
        getPage().click("#RegisterVehicleButton");
        return new RegisterVehiclePage(getPitstop());
    }

    public VehicleDetailsPage selectVehicle(String licenseNumber) {
        getPage().click("//td[contains(text(),'" + licenseNumber + "')]");
        return new VehicleDetailsPage(getPitstop());
    }
}
