package nl.pitstop.webapp.models;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * A vehicle as returned by the VehicleManagementAPI and the WorkshopManagementAPI's refdata, and the form
 * model of the "register vehicle" page (see {@link Customer} for why this is a mutable JavaBean).
 */
public class Vehicle {

    /**
     * The license-number pattern of the form. It is also rendered into the page as
     * {@code data-val-regex-pattern} for the client-side (JavaScript) validation.
     */
    public static final String LICENSE_NUMBER_PATTERN =
            "^((\\d{1,3}|[a-zA-Z]{1,3})-){2}(\\d{1,3}|[a-zA-Z]{1,3})$";

    /*
     * Server side, the pattern gets the (?U) flag (UNICODE_CHARACTER_CLASS), so \d matches any Unicode digit, as in
     * the API's check (known issue Q36; [a-zA-Z] stays ASCII). @Pattern requires a full match, and treats null as
     * valid.
     */
    @NotNull(message = "The License number field is required.")
    @Pattern(regexp = "(?U)" + LICENSE_NUMBER_PATTERN, message = "LicenseNumber is not in a valid format.")
    private String licenseNumber;

    @NotNull(message = "The Brand field is required.")
    private String brand;

    @NotNull(message = "The Type field is required.")
    private String type;

    private String ownerId;

    public String getLicenseNumber() {
        return licenseNumber;
    }

    public void setLicenseNumber(String licenseNumber) {
        this.licenseNumber = licenseNumber;
    }

    public String getBrand() {
        return brand;
    }

    public void setBrand(String brand) {
        this.brand = brand;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(String ownerId) {
        this.ownerId = ownerId;
    }
}
