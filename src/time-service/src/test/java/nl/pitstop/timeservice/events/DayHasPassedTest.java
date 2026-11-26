package nl.pitstop.timeservice.events;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import nl.pitstop.infrastructure.messaging.MessageSerializer;
import org.junit.jupiter.api.Test;

/** The wire format of {@code DayHasPassed} (see {@code contracts/samples/DayHasPassed.json}). */
class DayHasPassedTest {

    @Test
    void constructor_MessageIdOnly_FillsMessageTypeWithTheClassName() {
        DayHasPassed event = new DayHasPassed(UUID.randomUUID());

        assertThat(event.messageType()).isEqualTo("DayHasPassed");
    }

    @Test
    void serialize_DayHasPassed_MatchesTheCatalog() {
        UUID messageId = UUID.fromString("6c8d0e2f-7a9b-4c1d-9e5f-6a7b8c9d0eb5");

        String json = MessageSerializer.serialize(new DayHasPassed(messageId));

        assertThat(json).isEqualTo(
                "{\"messageId\":\"6c8d0e2f-7a9b-4c1d-9e5f-6a7b8c9d0eb5\",\"messageType\":\"DayHasPassed\"}");
    }
}
