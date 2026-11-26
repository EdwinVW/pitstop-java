package nl.pitstop.customermanagementapi.commands;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;

class RegisterCustomerTest {

    @Test
    void convenienceConstructor_FillsMessageTypeWithClassName() {
        RegisterCustomer command = new RegisterCustomer(UUID.randomUUID(), "c1", "n", "a", "p", "c", "t", "e");

        assertThat(command.messageType()).isEqualTo("RegisterCustomer");
    }
}
