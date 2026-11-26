package nl.pitstop.uitest.pagemodel.pages.workshopmanagement;

import nl.pitstop.uitest.pagemodel.PitstopApp;
import nl.pitstop.uitest.pagemodel.pages.PitstopPage;

/** Represents the WorkshopManagement page. */
public class WorkshopManagementPage extends PitstopPage {

    public WorkshopManagementPage(PitstopApp pitstop) {
        super("Workshop Management - overview", pitstop);
    }

    public RegisterMaintenanceJobPage registerMaintenanceJob() {
        getPage().click("#RegisterMaintenanceJobButton");
        return new RegisterMaintenanceJobPage(getPitstop());
    }

    public MaintenanceJobDetailsPage selectMaintenanceJob(String jobDescription) {
        getPage().click("//td[contains(text(),'" + jobDescription + "')]");
        return new MaintenanceJobDetailsPage(getPitstop());
    }
}
