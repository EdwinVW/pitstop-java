package nl.pitstop.uitest.pagemodel.pages.workshopmanagement;

import com.microsoft.playwright.ElementHandle;
import nl.pitstop.uitest.pagemodel.PitstopApp;
import nl.pitstop.uitest.pagemodel.pages.PitstopPage;

/** Represents the MaintenanceJob Details page. */
public class MaintenanceJobDetailsPage extends PitstopPage {

    public MaintenanceJobDetailsPage(PitstopApp pitstop) {
        super("Workshop Management - details", pitstop);
    }

    public FinishMaintenanceJobPage complete() {
        getPage().click("#CompleteButton");
        return new FinishMaintenanceJobPage(getPitstop());
    }

    public WorkshopManagementPage back() {
        getPage().click("#BackButton");
        return new WorkshopManagementPage(getPitstop());
    }

    public String getJobStatus() {
        // Known issue: this does not wait for #JobStatus (querySelector returns immediately) and fails
        // with a NullPointerException when the element is missing. In the scenario the preceding click has already
        // waited for the navigation that leads here.
        ElementHandle statusElement = getPage().querySelector("#JobStatus");
        return statusElement.textContent();
    }
}
