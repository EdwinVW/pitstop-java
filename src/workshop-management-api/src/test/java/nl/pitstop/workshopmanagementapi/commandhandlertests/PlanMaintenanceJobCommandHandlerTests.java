package nl.pitstop.workshopmanagementapi.commandhandlertests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

import nl.pitstop.infrastructure.messaging.Event;
import nl.pitstop.infrastructure.messaging.MessagePublisher;
import nl.pitstop.workshopmanagementapi.commandhandlers.PlanMaintenanceJobCommandHandler;
import nl.pitstop.workshopmanagementapi.commands.PlanMaintenanceJob;
import nl.pitstop.workshopmanagementapi.domain.entities.WorkshopPlanning;
import nl.pitstop.workshopmanagementapi.events.WorkshopPlanningEvent;
import nl.pitstop.workshopmanagementapi.repositories.EventSourceRepository;
import nl.pitstop.workshopmanagementapi.testdatabuilders.PlanMaintenanceJobCommandBuilder;
import nl.pitstop.workshopmanagementapi.testdatabuilders.WorkshopPlanningCreatedEventBuilder;
import org.junit.jupiter.api.Test;

/**
 * Tests of the {@code PlanMaintenanceJobCommandHandler}. Mockito stubs where a value is returned, a {@code verify(...)} per
 * expected call, and {@code verifyNoMoreInteractions(...)}.
 */
class PlanMaintenanceJobCommandHandlerTests {

    @Test
    @SuppressWarnings("unchecked")
    void given_An_Existing_Job_The_Handler_Should_Handle_The_Command() {
        // arrange
        LocalDate date = LocalDate.now();
        String workshopPlanningId = date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        List<WorkshopPlanningEvent> initializingEvents = List.of(
                new WorkshopPlanningCreatedEventBuilder().withDate(date.atStartOfDay()).build());
        WorkshopPlanning planning = new WorkshopPlanning(date, initializingEvents);

        PlanMaintenanceJob command = new PlanMaintenanceJobCommandBuilder()
                .build();

        MessagePublisher messagePublisherMock = mock(MessagePublisher.class);
        EventSourceRepository<WorkshopPlanning> repoMock = mock(EventSourceRepository.class);

        when(repoMock.getById(workshopPlanningId)).thenReturn(planning);

        PlanMaintenanceJobCommandHandler sut = new PlanMaintenanceJobCommandHandler(messagePublisherMock, repoMock);

        // act
        WorkshopPlanning result = sut.handleCommand(date, command);

        // assert
        verify(messagePublisherMock).publishMessage(eq("MaintenanceJobPlanned"), any(), eq(""));
        verifyNoMoreInteractions(messagePublisherMock);
        verify(repoMock).getById(workshopPlanningId);
        verify(repoMock).save(eq(planning.getId().value()), eq(1), eq(2), any());
        verifyNoMoreInteractions(repoMock);
        assertThat(result).isInstanceOf(WorkshopPlanning.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    void given_A_Non_Existing_Job_The_Handler_Should_Return_Null() {
        // (Despite its name, this test asserts that a planning is returned: a new one, saved with versions 0 → 2.)

        // arrange
        LocalDate date = LocalDate.now();
        String workshopPlanningId = date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        PlanMaintenanceJob command = new PlanMaintenanceJobCommandBuilder()
                .build();

        MessagePublisher messagePublisherMock = mock(MessagePublisher.class);
        EventSourceRepository<WorkshopPlanning> repoMock = mock(EventSourceRepository.class);

        when(repoMock.getById(workshopPlanningId)).thenReturn(null);

        PlanMaintenanceJobCommandHandler sut = new PlanMaintenanceJobCommandHandler(messagePublisherMock, repoMock);

        // act
        WorkshopPlanning result = sut.handleCommand(date, command);

        // assert
        verify(messagePublisherMock).publishMessage(eq("WorkshopPlanningCreated"), any(), eq(""));
        verify(messagePublisherMock).publishMessage(eq("MaintenanceJobPlanned"), any(), eq(""));
        verifyNoMoreInteractions(messagePublisherMock);
        verify(repoMock).getById(workshopPlanningId);
        verify(repoMock).save(eq(workshopPlanningId), eq(0), eq(2), argThat((List<? extends Event> p) ->
                p.getFirst().messageType().equals("WorkshopPlanningCreated") &&
                p.getLast().messageType().equals("MaintenanceJobPlanned")));
        verifyNoMoreInteractions(repoMock);
        assertThat(result).isInstanceOf(WorkshopPlanning.class);
    }
}
