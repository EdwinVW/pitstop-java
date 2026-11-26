package nl.pitstop.infrastructure.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import nl.pitstop.infrastructure.messaging.testmessages.CustomerInfo;
import nl.pitstop.infrastructure.messaging.testmessages.DayHasPassed;
import nl.pitstop.infrastructure.messaging.testmessages.MaintenanceJobPlanned;
import nl.pitstop.infrastructure.messaging.testmessages.VehicleInfo;
import nl.pitstop.infrastructure.messaging.testmessages.WorkshopPlanningCreated;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class MessageSerializerTest {

    private static final UUID MESSAGE_ID = UUID.fromString("6c8d0e2f-7a9b-4c1d-9e5f-6a7b8c9d0eb5");

    enum JobStatus { PLANNED, IN_PROGRESS }

    record StatusMessage(JobStatus status) {
    }

    // Only a subset of the fields of MaintenanceJobPlanned, as a consumer would declare it.
    record TrimmedJobPlanned(UUID messageId, String messageType, UUID jobId) {
    }

    @Test
    void convenienceConstructorFillsMessageTypeWithSimpleClassName() {
        DayHasPassed message = new DayHasPassed(MESSAGE_ID);

        assertThat(message.messageType()).isEqualTo("DayHasPassed");
        assertThat(MessageSerializer.serialize(message)).isEqualTo(
                "{\"messageId\":\"6c8d0e2f-7a9b-4c1d-9e5f-6a7b8c9d0eb5\",\"messageType\":\"DayHasPassed\"}");
    }

    @Test
    void serializesCamelCasePropertiesInDeclarationOrderAndNestedObjects() {
        MaintenanceJobPlanned message = new MaintenanceJobPlanned(MESSAGE_ID, MESSAGE_ID,
                LocalDateTime.of(2026, 11, 26, 8, 0), LocalDateTime.of(2026, 11, 26, 11, 0),
                new CustomerInfo("c1", "Jan Jansen", "+31612345678"), new VehicleInfo("AB-123-C", "VW", "Golf"),
                "Replace front brake pads");

        JsonNode json = MessageSerializer.deserialize(MessageSerializer.serialize(message));

        assertThat(json.propertyNames()).containsExactly("messageId", "messageType", "jobId", "startTime",
                "endTime", "customerInfo", "vehicleInfo", "description");
        assertThat(json.get("customerInfo").propertyNames()).containsExactly("id", "name", "telephoneNumber");
        assertThat(json.get("vehicleInfo").propertyNames()).containsExactly("licenseNumber", "brand", "type");
    }

    @Test
    void writesLocalDateTimeAsIsoStringWithSecondsAndWithoutOffset() {
        // LocalDateTime.toString() would drop ":00" seconds; the wire format always has them.
        String json = MessageSerializer.serialize(
                new WorkshopPlanningCreated(MESSAGE_ID, LocalDateTime.of(2026, 11, 26, 0, 0)));
        String withFraction = MessageSerializer.serialize(
                new WorkshopPlanningCreated(MESSAGE_ID, LocalDateTime.of(2026, 11, 26, 8, 30, 15, 123_000_000)));

        assertThat(json).contains("\"date\":\"2026-11-26T00:00:00\"");
        assertThat(withFraction).contains("\"date\":\"2026-11-26T08:30:15.123\"");
    }

    @Test
    void readsLocalDateTimeWithAndWithoutFraction() {
        String json = "{\"messageId\":\"%s\",\"messageType\":\"WorkshopPlanningCreated\",\"date\":\"%s\"}";

        WorkshopPlanningCreated plain = MessageSerializer.deserialize(
                json.formatted(MESSAGE_ID, "2026-11-26T08:30:15"), WorkshopPlanningCreated.class);
        WorkshopPlanningCreated fraction = MessageSerializer.deserialize(
                json.formatted(MESSAGE_ID, "2026-11-26T08:30:15.1234567"), WorkshopPlanningCreated.class);

        assertThat(plain.date()).isEqualTo(LocalDateTime.of(2026, 11, 26, 8, 30, 15));
        assertThat(fraction.date()).isEqualTo(LocalDateTime.of(2026, 11, 26, 8, 30, 15, 123_456_700));
    }

    @Test
    void ignoresUnknownPropertiesSoConsumersCanDeclareOnlyWhatTheyNeed() {
        String json = MessageSerializer.serialize(new MaintenanceJobPlanned(MESSAGE_ID, MESSAGE_ID,
                LocalDateTime.of(2026, 11, 26, 8, 0), LocalDateTime.of(2026, 11, 26, 11, 0),
                new CustomerInfo("c1", "Jan Jansen", "+31612345678"), new VehicleInfo("AB-123-C", "VW", "Golf"),
                "Replace front brake pads"));

        TrimmedJobPlanned trimmed = MessageSerializer.deserialize(json, TrimmedJobPlanned.class);

        assertThat(trimmed).isEqualTo(new TrimmedJobPlanned(MESSAGE_ID, "MaintenanceJobPlanned", MESSAGE_ID));
    }

    @Test
    void writesAndReadsEnumsAsCamelCaseStrings() {
        String json = MessageSerializer.serialize(List.of(
                new StatusMessage(JobStatus.PLANNED), new StatusMessage(JobStatus.IN_PROGRESS)));

        assertThat(json).isEqualTo("[{\"status\":\"planned\"},{\"status\":\"inProgress\"}]");
        assertThat(MessageSerializer.deserialize("{\"status\":\"inProgress\"}", StatusMessage.class))
                .isEqualTo(new StatusMessage(JobStatus.IN_PROGRESS));
    }
}
