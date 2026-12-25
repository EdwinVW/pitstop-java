package nl.pitstop.customermanagementapi.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import nl.pitstop.customermanagementapi.commands.RegisterCustomer;
import org.springframework.data.domain.Persistable;

/**
 * A customer of the garage; the JPA entity for table {@code Customer} (see {@code V1__initial.sql}).
 *
 * <p>The API returns this entity as-is (no separate DTO), so its JSON shape is the
 * response body of the GET and POST endpoints: {@code customerId, name, address, postalCode, city,
 * telephoneNumber, emailAddress}.
 *
 * <p>Table and column names are explicit and PascalCase, and {@code PhysicalNamingStrategyStandardImpl}
 * (application.yml) keeps Hibernate from turning them into snake_case. Hibernate doesn't quote them, so
 * PostgreSQL folds them to the lowercase names of the schema ({@code customer}, {@code customerid}).
 */
@Entity
@Table(name = "Customer")
public class Customer implements Persistable<String> {

    @Id
    @Column(name = "CustomerId", length = 450)
    private String customerId;

    @Column(name = "Name")
    private String name;

    @Column(name = "Address")
    private String address;

    @Column(name = "PostalCode")
    private String postalCode;

    @Column(name = "City")
    private String city;

    @Column(name = "TelephoneNumber")
    private String telephoneNumber;

    @Column(name = "EmailAddress")
    private String emailAddress;

    /*
     * Why Persistable: the id is assigned by the client, so Spring Data's save() would treat every
     * customer as existing and call merge(), which silently UPDATES a customer with a duplicate id.
     * This flag makes save() call persist() for new instances, so a duplicate id fails with a
     * primary-key violation (and the controller returns 500).
     * It is reset after loading or storing the entity.
     */
    @Transient
    private boolean isNew = true;

    /** Required by JPA. */
    protected Customer() {
    }

    public Customer(String customerId, String name, String address, String postalCode, String city,
            String telephoneNumber, String emailAddress) {
        this.customerId = customerId;
        this.name = name;
        this.address = address;
        this.postalCode = postalCode;
        this.city = city;
        this.telephoneNumber = telephoneNumber;
        this.emailAddress = emailAddress;
    }

    /** Maps the {@code RegisterCustomer} command onto a new customer. */
    public static Customer createFrom(RegisterCustomer command) {
        return new Customer(
                command.customerId(),
                command.name(),
                command.address(),
                command.postalCode(),
                command.city(),
                command.telephoneNumber(),
                command.emailAddress());
    }

    // Persistable: hidden from the JSON, because these are not properties of a customer.

    @Override
    @JsonIgnore
    public String getId() {
        return customerId;
    }

    @Override
    @JsonIgnore
    public boolean isNew() {
        return isNew;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        this.isNew = false;
    }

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

    // Possible v2 functionality: a LoyaltyLevel derived from City. Not implemented.
}
