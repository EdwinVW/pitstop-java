package nl.pitstop.uitest.pagemodel.pages.customermanagement;

import nl.pitstop.uitest.pagemodel.PitstopApp;
import nl.pitstop.uitest.pagemodel.pages.PitstopPage;

/** Represents the CustomerManagement page. */
public class CustomerManagementPage extends PitstopPage {

    public CustomerManagementPage(PitstopApp pitstop) {
        super("Customer Management - overview", pitstop);
    }

    public RegisterCustomerPage registerCustomer() {
        getPage().click("#RegisterCustomerButton");
        return new RegisterCustomerPage(getPitstop());
    }

    public CustomerDetailsPage selectCustomer(String customerName) {
        getPage().click("//td[contains(text(),'" + customerName + "')]");
        return new CustomerDetailsPage(getPitstop());
    }
}
