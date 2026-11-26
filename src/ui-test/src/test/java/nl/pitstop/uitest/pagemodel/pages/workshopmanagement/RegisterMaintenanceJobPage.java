package nl.pitstop.uitest.pagemodel.pages.workshopmanagement;

import com.microsoft.playwright.ElementHandle;
import nl.pitstop.uitest.pagemodel.PitstopApp;
import nl.pitstop.uitest.pagemodel.pages.PitstopPage;

/** Represents the Register MaintenanceJob page. */
public class RegisterMaintenanceJobPage extends PitstopPage {

    public RegisterMaintenanceJobPage(PitstopApp pitstop) {
        super("Workshop Management - schedule maintenance", pitstop);
    }

    public RegisterMaintenanceJobPage fillJobDetails(String startTime, String endTime, String description,
            String licenseNumber) {
        getPage().fill("[name=\"StartTime\"]", startTime);
        getPage().fill("[name=\"EndTime\"]", endTime);
        getPage().fill("[name=\"Description\"]", description);

        // The vehicle is selected by its option value (the license number).
        getPage().selectOption("#SelectedVehicleLicenseNumber", licenseNumber);

        return this;
    }

    public WorkshopManagementPage submit() {
        getPage().click("#SubmitButton");
        return new WorkshopManagementPage(getPitstop());
    }

    /** Submit the form expecting a business rule violation. The page re-renders with an error message. */
    public RegisterMaintenanceJobPage submitExpectingError() {
        getPage().click("#SubmitButton");
        return this;
    }

    /**
     * Returns the business rule violation error message, or {@code null} if no error is shown.
     * The error is displayed in a {@code div.alert-danger} on the New view.
     */
    public String getErrorMessage() {
        ElementHandle errorElement = getPage().querySelector(".alert-danger label");
        if (errorElement == null) {
            return null;
        }
        return errorElement.textContent();
    }

    public WorkshopManagementPage cancel() {
        getPage().click("#CancelButton");
        return new WorkshopManagementPage(getPitstop());
    }
}
