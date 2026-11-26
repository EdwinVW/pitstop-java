package nl.pitstop.workshopmanagementapi.repositories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.UUID;

import nl.pitstop.workshopmanagementapi.events.WorkshopPlanningCreated;
import nl.pitstop.workshopmanagementapi.events.WorkshopPlanningEvent;
import nl.pitstop.workshopmanagementapi.testdatabuilders.MaintenanceJobFinishedEventBuilder;
import nl.pitstop.workshopmanagementapi.testdatabuilders.MaintenanceJobPlannedEventBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Tests for the parts of the event store that need no database: the event-type
 * registry and the (de)serialization of the {@code EventData} column. The SQL flow (DB creation, optimistic
 * concurrency) needs a running SQL Server and is not covered by these unit tests.
 */
class SqlServerWorkshopPlanningEventSourceRepositoryTests {

    static WorkshopPlanningEvent[] events() {
        return new WorkshopPlanningEvent[] {
                new WorkshopPlanningCreated(UUID.randomUUID(), LocalDate.of(2026, 11, 26).atStartOfDay()),
                new MaintenanceJobPlannedEventBuilder().build(),
                new MaintenanceJobFinishedEventBuilder().build()
        };
    }

    @Test
    void eventTypes_Contains_Every_WorkshopPlanningEvent_By_Its_MessageType() {
        // The sealed interface is the compiler-checked list of event types; the registry must cover all of them.
        assertThat(SqlServerWorkshopPlanningEventSourceRepository.EVENT_TYPES.values())
                .containsExactlyInAnyOrder(Arrays.stream(WorkshopPlanningEvent.class.getPermittedSubclasses())
                        .toArray(Class[]::new));
        SqlServerWorkshopPlanningEventSourceRepository.EVENT_TYPES
                .forEach((messageType, type) -> assertThat(type.getSimpleName()).isEqualTo(messageType));
    }

    @ParameterizedTest
    @MethodSource("events")
    void eventData_RoundTrips_Through_The_Registry(WorkshopPlanningEvent event) {
        String eventData = SqlServerWorkshopPlanningEventSourceRepository.serializeEventData(event);

        WorkshopPlanningEvent restored =
                SqlServerWorkshopPlanningEventSourceRepository.deserializeEventData(event.messageType(), eventData);

        assertThat(restored).isEqualTo(event);
    }

    @Test
    void serializeEventData_Writes_Indented_CamelCase_Json() {
        WorkshopPlanningCreated event = new WorkshopPlanningCreated(
                UUID.fromString("5e6f7a8b-9c0d-4e1f-8a2b-3c4d5e6f7a8b"), LocalDate.of(2026, 11, 26).atStartOfDay());

        String eventData = SqlServerWorkshopPlanningEventSourceRepository.serializeEventData(event);

        // Indented JSON; the property names are camelCase (ADR-0010).
        assertThat(eventData.lines()).hasSize(5);
        assertThat(eventData).contains("\"messageId\" : \"5e6f7a8b-9c0d-4e1f-8a2b-3c4d5e6f7a8b\"",
                "\"messageType\" : \"WorkshopPlanningCreated\"", "\"date\" : \"2026-11-26T00:00:00\"");
    }

    @Test
    void deserializeEventData_Unknown_MessageType_Throws() {
        assertThatThrownBy(() -> SqlServerWorkshopPlanningEventSourceRepository.deserializeEventData("Unknown", "{}"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Unknown event type 'Unknown' in the event store.");
    }
}
