package nl.pitstop.vehiclemanagementapi.events;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import nl.pitstop.infrastructure.messaging.MessageSerializer;
import nl.pitstop.vehiclemanagementapi.commands.RegisterVehicle;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class VehicleRegisteredTest {

    private static final RegisterVehicle COMMAND = new RegisterVehicle(UUID.randomUUID(), "AB-123-C", "Volkswagen",
            "Golf", "3f8a1c2e9b7d4e6fa0c5d3b2e1f4a6c7");

    @Test
    void createFrom_RegisterVehicle_CopiesAllFieldsWithNewMessageId() {
        VehicleRegistered event = VehicleRegistered.createFrom(COMMAND);

        assertThat(event.messageId()).isNotNull().isNotEqualTo(COMMAND.messageId());
        assertThat(event.messageType()).isEqualTo("VehicleRegistered");
        assertThat(event.licenseNumber()).isEqualTo("AB-123-C");
        assertThat(event.brand()).isEqualTo("Volkswagen");
        assertThat(event.type()).isEqualTo("Golf");
        assertThat(event.ownerId()).isEqualTo("3f8a1c2e9b7d4e6fa0c5d3b2e1f4a6c7");
    }

    @Test
    void serialize_UsesTheCatalogPropertyNamesInOrder() {
        JsonNode json = MessageSerializer.deserialize(MessageSerializer.serialize(VehicleRegistered.createFrom(COMMAND)));

        List<String> names = new ArrayList<>(json.propertyNames());
        assertThat(names).containsExactly("messageId", "messageType", "licenseNumber", "brand", "type", "ownerId");
        assertThat(json.get("messageType").asString()).isEqualTo("VehicleRegistered");
    }
}
