package nl.pitstop.customermanagementapi.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import nl.pitstop.customermanagementapi.commands.RegisterCustomer;
import org.junit.jupiter.api.Test;

class CustomerTest {

    @Test
    void createFrom_RegisterCustomer_CopiesAllFields() {
        RegisterCustomer command = new RegisterCustomer(UUID.randomUUID(), "c1", "Jan Jansen", "Hoofdstraat 1",
                "1234 AB", "Amsterdam", "+31612345678", "jan.jansen@example.com");

        Customer customer = Customer.createFrom(command);

        assertThat(customer.getCustomerId()).isEqualTo("c1");
        assertThat(customer.getName()).isEqualTo("Jan Jansen");
        assertThat(customer.getAddress()).isEqualTo("Hoofdstraat 1");
        assertThat(customer.getPostalCode()).isEqualTo("1234 AB");
        assertThat(customer.getCity()).isEqualTo("Amsterdam");
        assertThat(customer.getTelephoneNumber()).isEqualTo("+31612345678");
        assertThat(customer.getEmailAddress()).isEqualTo("jan.jansen@example.com");
    }

    @Test
    void isNew_NewInstance_IsTrueUntilStoredOrLoaded() {
        Customer customer = new Customer("c1", null, null, null, null, null, null);
        assertThat(customer.isNew()).isTrue();
        assertThat(customer.getId()).isEqualTo("c1");

        customer.markNotNew(); // called by JPA after persist/load

        assertThat(customer.isNew()).isFalse();
    }
}
