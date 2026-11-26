package nl.pitstop.invoiceservice.modeltests;

import static org.assertj.core.api.Assertions.assertThat;

import nl.pitstop.invoiceservice.events.CustomerRegistered;
import nl.pitstop.invoiceservice.model.Customer;
import nl.pitstop.invoiceservice.testdatabuilders.CustomerRegisteredEventBuilder;
import org.junit.jupiter.api.Test;

class CustomerTests {

    @Test
    void createFrom_Should_Map_All_Fields_From_CustomerRegistered_Event() {
        // arrange
        CustomerRegisteredEventBuilder builder = new CustomerRegisteredEventBuilder();
        CustomerRegistered ev = builder.build();

        // act
        Customer sut = Customer.createFrom(ev);

        // assert
        assertThat(sut.customerId()).isEqualTo(builder.getCustomerId());
        assertThat(sut.name()).isEqualTo(builder.getName());
        assertThat(sut.address()).isEqualTo(builder.getAddress());
        assertThat(sut.postalCode()).isEqualTo(builder.getPostalCode());
        assertThat(sut.city()).isEqualTo(builder.getCity());
    }
}
