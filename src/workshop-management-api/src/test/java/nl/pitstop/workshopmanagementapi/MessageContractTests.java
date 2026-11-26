package nl.pitstop.workshopmanagementapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.stream.Stream;

import nl.pitstop.infrastructure.messaging.Message;
import nl.pitstop.infrastructure.messaging.MessageSerializer;
import nl.pitstop.workshopmanagementapi.commands.FinishMaintenanceJob;
import nl.pitstop.workshopmanagementapi.commands.PlanMaintenanceJob;
import nl.pitstop.workshopmanagementapi.events.MaintenanceJobFinished;
import nl.pitstop.workshopmanagementapi.events.MaintenanceJobPlanned;
import nl.pitstop.workshopmanagementapi.events.WorkshopPlanningCreated;
import nl.pitstop.workshopmanagementapi.events.WorkshopPlanningEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Contract tests: the event and command records of this service match the contract in
 * {@code contracts/message-catalog.md}. Every sample is read into the record and written back without losing or
 * adding fields.
 *
 * <p>The samples live outside this project ({@code src/contracts/samples}); when they are not there (e.g. a
 * build with only this folder), the tests are skipped instead of failing.
 */
class MessageContractTests {

    // Surefire runs with the project directory as working directory: src/workshop-management-api.
    private static final Path SAMPLES = Path.of("../contracts/samples");

    static Stream<Arguments> samples() {
        return Stream.of(
                Arguments.of(SAMPLES.resolve("WorkshopPlanningCreated.json"), WorkshopPlanningCreated.class),
                Arguments.of(SAMPLES.resolve("MaintenanceJobPlanned.json"), MaintenanceJobPlanned.class),
                Arguments.of(SAMPLES.resolve("MaintenanceJobFinished.json"), MaintenanceJobFinished.class),
                Arguments.of(SAMPLES.resolve("commands/PlanMaintenanceJob.json"), PlanMaintenanceJob.class),
                Arguments.of(SAMPLES.resolve("commands/FinishMaintenanceJob.json"), FinishMaintenanceJob.class));
    }

    @ParameterizedTest(name = "{1}")
    @MethodSource("samples")
    void sample_RoundTrips_Through_Its_Record_Without_Losing_Or_Adding_Fields(Path sample,
            Class<? extends Message> type) throws IOException {
        assumeTrue(Files.exists(sample), "contracts/samples not available");
        String json = Files.readString(sample);

        Message message = MessageSerializer.deserialize(json, type);
        String serialized = MessageSerializer.serialize(message);

        assertThat(message.messageType()).isEqualTo(type.getSimpleName());
        assertThat(message.messageId()).isNotNull();
        // Tree comparison: same properties, nesting and values; property order and whitespace don't matter.
        assertThat(MessageSerializer.deserialize(serialized)).isEqualTo(MessageSerializer.deserialize(json));
    }

    @Test
    void every_WorkshopPlanningEvent_Is_A_Published_Event_With_A_Sample() {
        // The permitted subclasses are the event types the event store must know (the type registry of 6b).
        assumeTrue(Files.exists(SAMPLES), "contracts/samples not available");

        assertThat(Arrays.stream(WorkshopPlanningEvent.class.getPermittedSubclasses()).map(Class::getSimpleName))
                .containsExactlyInAnyOrder("WorkshopPlanningCreated", "MaintenanceJobPlanned", "MaintenanceJobFinished")
                .allMatch(name -> Files.exists(SAMPLES.resolve(name + ".json")));
    }
}
