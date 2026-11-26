package nl.pitstop.infrastructure.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import nl.pitstop.infrastructure.messaging.testmessages.CustomerInfo;
import nl.pitstop.infrastructure.messaging.testmessages.CustomerRegistered;
import nl.pitstop.infrastructure.messaging.testmessages.DayHasPassed;
import nl.pitstop.infrastructure.messaging.testmessages.FinishMaintenanceJob;
import nl.pitstop.infrastructure.messaging.testmessages.MaintenanceJobFinished;
import nl.pitstop.infrastructure.messaging.testmessages.MaintenanceJobPlanned;
import nl.pitstop.infrastructure.messaging.testmessages.PlanMaintenanceJob;
import nl.pitstop.infrastructure.messaging.testmessages.RegisterCustomer;
import nl.pitstop.infrastructure.messaging.testmessages.RegisterVehicle;
import nl.pitstop.infrastructure.messaging.testmessages.VehicleInfo;
import nl.pitstop.infrastructure.messaging.testmessages.VehicleRegistered;
import nl.pitstop.infrastructure.messaging.testmessages.WorkshopPlanningCreated;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;

/**
 * Proves that the samples in {@code contracts/samples} (the contract every service is built against)
 * match the message records: every field is read, and writing the record back gives the same JSON.
 */
class SampleRoundTripTest {

    // Surefire runs with the module directory as working directory: src/infrastructure-messaging.
    private static final Path SAMPLES = Path.of("../contracts/samples");

    private static final Map<String, Class<? extends Message>> EVENTS = Map.of(
            "CustomerRegistered", CustomerRegistered.class,
            "VehicleRegistered", VehicleRegistered.class,
            "WorkshopPlanningCreated", WorkshopPlanningCreated.class,
            "MaintenanceJobPlanned", MaintenanceJobPlanned.class,
            "MaintenanceJobFinished", MaintenanceJobFinished.class,
            "DayHasPassed", DayHasPassed.class);

    private static final Map<String, Class<? extends Message>> COMMANDS = Map.of(
            "RegisterCustomer", RegisterCustomer.class,
            "RegisterVehicle", RegisterVehicle.class,
            "PlanMaintenanceJob", PlanMaintenanceJob.class,
            "FinishMaintenanceJob", FinishMaintenanceJob.class);

    static Stream<Arguments> samples() {
        return Stream.concat(
                EVENTS.entrySet().stream()
                        .map(e -> Arguments.of(SAMPLES.resolve(e.getKey() + ".json"), e.getValue())),
                COMMANDS.entrySet().stream()
                        .map(e -> Arguments.of(SAMPLES.resolve("commands").resolve(e.getKey() + ".json"), e.getValue())));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("samples")
    void sampleRoundTripsThroughItsRecordWithoutLosingOrAddingFields(Path sample, Class<? extends Message> type)
            throws IOException {
        String json = Files.readString(sample);

        Message message = MessageSerializer.deserialize(json, type);
        String serialized = MessageSerializer.serialize(message);

        assertThat(message.messageType()).isEqualTo(type.getSimpleName());
        assertThat(message.messageId()).isNotNull();
        // Tree comparison: same properties, nesting and values; property order and whitespace don't matter.
        assertThat(MessageSerializer.deserialize(serialized)).isEqualTo(MessageSerializer.deserialize(json));
    }

    @Test
    void samplesFolderContainsExactlyTheSixPublishableEvents() throws IOException {
        // scripts/publish-test-message.sh publishes contracts/samples/<MessageType>.json, so this folder
        // must hold exactly the events; the HTTP commands live in the commands sub-folder.
        try (Stream<Path> files = Files.list(SAMPLES)) {
            assertThat(files.filter(Files::isRegularFile).map(p -> p.getFileName().toString()))
                    .containsExactlyInAnyOrderElementsOf(EVENTS.keySet().stream().map(n -> n + ".json").toList());
        }
        try (Stream<Path> files = Files.list(SAMPLES.resolve("commands"))) {
            assertThat(files.map(p -> p.getFileName().toString()))
                    .containsExactlyInAnyOrderElementsOf(COMMANDS.keySet().stream().map(n -> n + ".json").toList());
        }
    }

    @Test
    void maintenanceJobPlannedSampleHasNamedNestedObjects() throws IOException {
        String json = Files.readString(SAMPLES.resolve("MaintenanceJobPlanned.json"));

        MaintenanceJobPlanned planned = MessageSerializer.deserialize(json, MaintenanceJobPlanned.class);
        JsonNode tree = MessageSerializer.deserialize(json);

        assertThat(planned.jobId()).isEqualTo(UUID.fromString("0b6f1a5e-7c2d-4e8f-9a3b-5d4c6e7f8a9b"));
        assertThat(planned.startTime()).isEqualTo(LocalDateTime.of(2026, 11, 26, 8, 0));
        assertThat(planned.endTime()).isEqualTo(LocalDateTime.of(2026, 11, 26, 11, 0));
        assertThat(planned.customerInfo())
                .isEqualTo(new CustomerInfo("3f8a1c2e9b7d4e6fa0c5d3b2e1f4a6c7", "Jan Jansen", "+31612345678"));
        assertThat(planned.vehicleInfo()).isEqualTo(new VehicleInfo("AB-123-C", "Volkswagen", "Golf"));
        assertThat(planned.description()).isEqualTo("Replace front brake pads");
        assertThat(tree.toString()).doesNotContain("Item1", "Item2", "Item3");
    }

    @Test
    void samplesReferToEachOther() throws IOException {
        // The samples tell one consistent story (customer -> vehicle -> planned -> finished job), so
        // publishing them in that order works for every consumer.
        CustomerRegistered customer = read("CustomerRegistered.json", CustomerRegistered.class);
        VehicleRegistered vehicle = read("VehicleRegistered.json", VehicleRegistered.class);
        MaintenanceJobPlanned planned = read("MaintenanceJobPlanned.json", MaintenanceJobPlanned.class);
        MaintenanceJobFinished finished = read("MaintenanceJobFinished.json", MaintenanceJobFinished.class);
        WorkshopPlanningCreated planning = read("WorkshopPlanningCreated.json", WorkshopPlanningCreated.class);

        assertThat(vehicle.ownerId()).isEqualTo(customer.customerId());
        assertThat(planned.customerInfo().id()).isEqualTo(customer.customerId());
        assertThat(planned.vehicleInfo().licenseNumber()).isEqualTo(vehicle.licenseNumber());
        assertThat(finished.jobId()).isEqualTo(planned.jobId());
        assertThat(planned.startTime().toLocalDate()).isEqualTo(planning.date().toLocalDate());
    }

    private static <T> T read(String file, Class<T> type) throws IOException {
        return MessageSerializer.deserialize(Files.readString(SAMPLES.resolve(file)), type);
    }
}
