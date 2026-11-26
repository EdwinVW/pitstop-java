package nl.pitstop.vehiclemanagementapi.commands;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;

class RegisterVehicleTest {

    @Test
    void convenienceConstructor_FillsMessageTypeWithClassName() {
        RegisterVehicle command = new RegisterVehicle(UUID.randomUUID(), "AB-123-C", "b", "t", "o");

        assertThat(command.messageType()).isEqualTo("RegisterVehicle");
    }
}
