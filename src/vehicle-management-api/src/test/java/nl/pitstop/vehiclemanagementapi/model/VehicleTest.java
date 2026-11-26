package nl.pitstop.vehiclemanagementapi.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import nl.pitstop.vehiclemanagementapi.commands.RegisterVehicle;
import org.junit.jupiter.api.Test;

class VehicleTest {

    @Test
    void createFrom_RegisterVehicle_CopiesAllFields() {
        RegisterVehicle command = new RegisterVehicle(UUID.randomUUID(), "AB-123-C", "Volkswagen", "Golf",
                "3f8a1c2e9b7d4e6fa0c5d3b2e1f4a6c7");

        Vehicle vehicle = Vehicle.createFrom(command);

        assertThat(vehicle.getLicenseNumber()).isEqualTo("AB-123-C");
        assertThat(vehicle.getBrand()).isEqualTo("Volkswagen");
        assertThat(vehicle.getType()).isEqualTo("Golf");
        // The owner is copied.
        assertThat(vehicle.getOwnerId()).isEqualTo("3f8a1c2e9b7d4e6fa0c5d3b2e1f4a6c7");
    }

    @Test
    void isNew_NewInstance_IsTrueUntilStoredOrLoaded() {
        Vehicle vehicle = new Vehicle("AB-123-C", null, null, null);
        assertThat(vehicle.isNew()).isTrue();
        assertThat(vehicle.getId()).isEqualTo("AB-123-C");

        vehicle.markNotNew(); // called by JPA after persist/load

        assertThat(vehicle.isNew()).isFalse();
    }
}
