package nl.pitstop.customermanagementapi.events;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import nl.pitstop.customermanagementapi.commands.RegisterCustomer;
import nl.pitstop.infrastructure.messaging.MessageSerializer;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class CustomerRegisteredTest {

    private static final RegisterCustomer COMMAND = new RegisterCustomer(UUID.randomUUID(), "c1", "Jan Jansen",
            "Hoofdstraat 1", "1234 AB", "Amsterdam", "+31612345678", "jan.jansen@example.com");

    @Test
    void createFrom_RegisterCustomer_CopiesAllFieldsWithNewMessageId() {
        CustomerRegistered event = CustomerRegistered.createFrom(COMMAND);

        assertThat(event.messageId()).isNotNull().isNotEqualTo(COMMAND.messageId());
        assertThat(event.messageType()).isEqualTo("CustomerRegistered");
        assertThat(event.customerId()).isEqualTo("c1");
        assertThat(event.name()).isEqualTo("Jan Jansen");
        assertThat(event.address()).isEqualTo("Hoofdstraat 1");
        assertThat(event.postalCode()).isEqualTo("1234 AB");
        assertThat(event.city()).isEqualTo("Amsterdam");
        assertThat(event.telephoneNumber()).isEqualTo("+31612345678");
        assertThat(event.emailAddress()).isEqualTo("jan.jansen@example.com");
    }

    @Test
    void serialize_UsesTheCatalogPropertyNamesInOrder() {
        JsonNode json = MessageSerializer.deserialize(MessageSerializer.serialize(CustomerRegistered.createFrom(COMMAND)));

        List<String> names = new ArrayList<>(json.propertyNames());
        assertThat(names).containsExactly("messageId", "messageType", "customerId", "name", "address",
                "postalCode", "city", "telephoneNumber", "emailAddress");
        assertThat(json.get("messageType").asString()).isEqualTo("CustomerRegistered");
    }
}
