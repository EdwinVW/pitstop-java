package nl.pitstop.webapp.models;

import jakarta.validation.constraints.NotNull;
import nl.pitstop.webapp.validation.EmailAddress;

/**
 * A customer as returned by the CustomerManagementAPI (and, with fewer fields, by the WorkshopManagementAPI's
 * refdata), and the form model of the "register customer" page.
 *
 * <p>A mutable JavaBean, not a record: Spring MVC binds the form fields ({@code Customer.Name}, ...) through
 * setters. The validation messages contain the display names of the fields. {@code @NotNull} means
 * "required", because empty and whitespace-only form values are bound as {@code null}
 * ({@link nl.pitstop.webapp.controllers.FormBindingAdvice}).
 */
public class Customer {

    private String customerId;

    @NotNull(message = "The Name field is required.")
    private String name;

    @NotNull(message = "The Address field is required.")
    private String address;

    @NotNull(message = "The Postal code field is required.")
    private String postalCode;

    @NotNull(message = "The City field is required.")
    private String city;

    @NotNull(message = "The Phonenumber field is required.")
    private String telephoneNumber;

    @NotNull(message = "The Email address field is required.")
    @EmailAddress(message = "The Email address field is not a valid e-mail address.")
    private String emailAddress;

    // Never returned by the API; the details view shows the loyalty image only when it is set.
    private Integer loyaltyLevel;

    public String getCustomerId() {
        return customerId;
    }

    public void setCustomerId(String customerId) {
        this.customerId = customerId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getPostalCode() {
        return postalCode;
    }

    public void setPostalCode(String postalCode) {
        this.postalCode = postalCode;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getTelephoneNumber() {
        return telephoneNumber;
    }

    public void setTelephoneNumber(String telephoneNumber) {
        this.telephoneNumber = telephoneNumber;
    }

    public String getEmailAddress() {
        return emailAddress;
    }

    public void setEmailAddress(String emailAddress) {
        this.emailAddress = emailAddress;
    }

    public Integer getLoyaltyLevel() {
        return loyaltyLevel;
    }

    public void setLoyaltyLevel(Integer loyaltyLevel) {
        this.loyaltyLevel = loyaltyLevel;
    }
}
