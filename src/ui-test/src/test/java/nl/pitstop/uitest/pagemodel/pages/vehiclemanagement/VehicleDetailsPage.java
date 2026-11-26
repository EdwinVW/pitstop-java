package nl.pitstop.uitest.pagemodel.pages.vehiclemanagement;

import nl.pitstop.uitest.pagemodel.PitstopApp;
import nl.pitstop.uitest.pagemodel.pages.PitstopPage;

/** Represents the VehicleDetails page. */
public class VehicleDetailsPage extends PitstopPage {

    public VehicleDetailsPage(PitstopApp pitstop) {
        super("Vehicle Management - details", pitstop);
    }

    public VehicleManagementPage back() {
        getPage().click("#BackButton");
        return new VehicleManagementPage(getPitstop());
    }
}
