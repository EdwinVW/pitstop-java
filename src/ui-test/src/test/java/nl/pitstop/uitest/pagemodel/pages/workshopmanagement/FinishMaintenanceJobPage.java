package nl.pitstop.uitest.pagemodel.pages.workshopmanagement;

import nl.pitstop.uitest.pagemodel.PitstopApp;
import nl.pitstop.uitest.pagemodel.pages.PitstopPage;

/** Represents the Finish MaintenanceJob page. */
public class FinishMaintenanceJobPage extends PitstopPage {

    public FinishMaintenanceJobPage(PitstopApp pitstop) {
        super("Workshop Management - finish maintenance job", pitstop);
    }

    public FinishMaintenanceJobPage fillJobDetails(String actualStartTime, String actualEndTime, String notes) {
        getPage().fill("[name=\"ActualStartTime\"]", actualStartTime);
        getPage().fill("[name=\"ActualEndTime\"]", actualEndTime);
        getPage().fill("[name=\"Notes\"]", notes);

        return this;
    }

    public MaintenanceJobDetailsPage complete() {
        getPage().click("#CompleteButton");
        return new MaintenanceJobDetailsPage(getPitstop());
    }

    public MaintenanceJobDetailsPage cancel() {
        // The page's way back is "#BackButton" (there is no "#CancelButton").
        getPage().click("#BackButton");
        return new MaintenanceJobDetailsPage(getPitstop());
    }
}
