package nl.pitstop.uitest.pagemodel;

import nl.pitstop.uitest.pagemodel.pages.AboutPage;
import nl.pitstop.uitest.pagemodel.pages.HomePage;
import nl.pitstop.uitest.pagemodel.pages.customermanagement.CustomerManagementPage;
import nl.pitstop.uitest.pagemodel.pages.vehiclemanagement.VehicleManagementPage;
import nl.pitstop.uitest.pagemodel.pages.workshopmanagement.WorkshopManagementPage;

public class MainMenu {

    private final PitstopApp pitstop;

    public MainMenu(PitstopApp pitstop) {
        this.pitstop = pitstop;
    }

    // The ids contain a dot ("MainMenu.Home"), which CSS reads as a class selector, hence the escape.
    public HomePage home() {
        pitstop.getPage().click("#MainMenu\\.Home");
        return new HomePage(pitstop);
    }

    public CustomerManagementPage customerManagement() {
        pitstop.getPage().click("#MainMenu\\.CustomerManagement");
        return new CustomerManagementPage(pitstop);
    }

    public VehicleManagementPage vehicleManagement() {
        pitstop.getPage().click("#MainMenu\\.VehicleManagement");
        return new VehicleManagementPage(pitstop);
    }

    public WorkshopManagementPage workshopManagement() {
        pitstop.getPage().click("#MainMenu\\.WorkshopManagement");
        return new WorkshopManagementPage(pitstop);
    }

    public AboutPage about() {
        pitstop.getPage().click("#MainMenu\\.About");
        return new AboutPage(pitstop);
    }
}
