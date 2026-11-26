package nl.pitstop.uitest.pagemodel.pages.customermanagement;

import nl.pitstop.uitest.pagemodel.PitstopApp;
import nl.pitstop.uitest.pagemodel.pages.PitstopPage;

/** Represents the CustomerDetails page. */
public class CustomerDetailsPage extends PitstopPage {

    public CustomerDetailsPage(PitstopApp pitstop) {
        super("Customer Management - details", pitstop);
    }

    public CustomerManagementPage back() {
        getPage().click("#BackButton");
        return new CustomerManagementPage(getPitstop());
    }
}
