package nl.pitstop.uitest.pagemodel.pages.customermanagement;

import nl.pitstop.uitest.pagemodel.PitstopApp;
import nl.pitstop.uitest.pagemodel.pages.PitstopPage;

/** Represents the RegisterCustomer page. */
public class RegisterCustomerPage extends PitstopPage {

    public RegisterCustomerPage(PitstopApp pitstop) {
        super("Customer Management - register customer", pitstop);
    }

    public RegisterCustomerPage fillCustomerDetails(String name, String address,
            String city, String postalCode, String telephoneNumber, String emailAddress) {
        getPage().fill("[name=\"Customer.Name\"]", name);
        getPage().fill("[name=\"Customer.Address\"]", address);
        getPage().fill("[name=\"Customer.PostalCode\"]", postalCode);
        getPage().fill("[name=\"Customer.City\"]", city);
        getPage().fill("[name=\"Customer.TelephoneNumber\"]", telephoneNumber);
        getPage().fill("[name=\"Customer.EmailAddress\"]", emailAddress);
        return this;
    }

    public CustomerManagementPage submit() {
        getPage().click("#SubmitButton");
        return new CustomerManagementPage(getPitstop());
    }

    public CustomerManagementPage cancel() {
        getPage().click("#CancelButton");
        return new CustomerManagementPage(getPitstop());
    }
}
