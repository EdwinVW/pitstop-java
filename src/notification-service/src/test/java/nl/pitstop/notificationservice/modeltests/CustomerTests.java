package nl.pitstop.notificationservice.modeltests;

import static org.assertj.core.api.Assertions.assertThat;

import nl.pitstop.notificationservice.events.CustomerRegistered;
import nl.pitstop.notificationservice.model.Customer;
import nl.pitstop.notificationservice.testdatabuilders.CustomerRegisteredEventBuilder;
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
        assertThat(sut.telephoneNumber()).isEqualTo(builder.getTelephoneNumber());
        assertThat(sut.emailAddress()).isEqualTo(builder.getEmailAddress());
    }
}
