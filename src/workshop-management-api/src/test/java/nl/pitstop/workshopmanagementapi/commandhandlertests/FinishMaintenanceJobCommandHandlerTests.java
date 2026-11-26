package nl.pitstop.workshopmanagementapi.commandhandlertests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

import nl.pitstop.infrastructure.messaging.MessagePublisher;
import nl.pitstop.workshopmanagementapi.commandhandlers.FinishMaintenanceJobCommandHandler;
import nl.pitstop.workshopmanagementapi.commands.FinishMaintenanceJob;
import nl.pitstop.workshopmanagementapi.domain.entities.WorkshopPlanning;
import nl.pitstop.workshopmanagementapi.events.WorkshopPlanningEvent;
import nl.pitstop.workshopmanagementapi.repositories.EventSourceRepository;
import nl.pitstop.workshopmanagementapi.testdatabuilders.FinishMaintenanceJobCommandBuilder;
import nl.pitstop.workshopmanagementapi.testdatabuilders.MaintenanceJobPlannedEventBuilder;
import nl.pitstop.workshopmanagementapi.testdatabuilders.WorkshopPlanningCreatedEventBuilder;
import org.junit.jupiter.api.Test;

/**
 * Tests of the {@code FinishMaintenanceJobCommandHandler}. Mockito stubs where a value is returned, a {@code verify(...)} per
 * expected call, and {@code verifyNoMoreInteractions(...)}.
 */
class FinishMaintenanceJobCommandHandlerTests {

    @Test
    @SuppressWarnings("unchecked")
    void finishMaintenanceJob_Handler_Should_Handle_Command() {
        // arrange
        LocalDate date = LocalDate.now();
        String workshopPlanningId = date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        UUID jobId = UUID.randomUUID();
        LocalDateTime startTime = date.atStartOfDay().plusHours(8);
        LocalDateTime endTime = date.atStartOfDay().plusHours(11);
        LocalDateTime actualStartTime = date.atStartOfDay().plusHours(9);
        LocalDateTime actualEndTime = date.atStartOfDay().plusHours(12);
        List<WorkshopPlanningEvent> initializingEvents = List.of(
                new WorkshopPlanningCreatedEventBuilder()
                        .withDate(date.atStartOfDay())
                        .build(),
                new MaintenanceJobPlannedEventBuilder()
                        .withStartTime(startTime)
                        .withEndTime(endTime)
                        .withJobId(jobId)
                        .build());
        WorkshopPlanning planning = new WorkshopPlanning(date, initializingEvents);

        FinishMaintenanceJob command = new FinishMaintenanceJobCommandBuilder()
                .withJobId(jobId)
                .withActualStartTime(actualStartTime)
                .withActualEndTime(actualEndTime)
                .build();

        MessagePublisher messagePublisherMock = mock(MessagePublisher.class);
        EventSourceRepository<WorkshopPlanning> repoMock = mock(EventSourceRepository.class);

        when(repoMock.getById(workshopPlanningId)).thenReturn(planning);

        FinishMaintenanceJobCommandHandler sut = new FinishMaintenanceJobCommandHandler(messagePublisherMock, repoMock);

        // act
        sut.handleCommand(date, command);

        // assert
        verify(messagePublisherMock).publishMessage(eq("MaintenanceJobFinished"), any(), eq(""));
        verifyNoMoreInteractions(messagePublisherMock);
        verify(repoMock).getById(workshopPlanningId);
        verify(repoMock).save(eq(planning.getId().value()), eq(2), eq(3), any());
        verifyNoMoreInteractions(repoMock);
    }

    @Test
    @SuppressWarnings("unchecked")
    void given_A_Non_Existing_Job_The_Handler_Should_Return_Null() {
        // arrange
        LocalDate date = LocalDate.now();
        String workshopPlanningId = date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        UUID jobId = UUID.randomUUID();
        LocalDateTime actualStartTime = date.atStartOfDay().plusHours(9);
        LocalDateTime actualEndTime = date.atStartOfDay().plusHours(12);
        FinishMaintenanceJob command = new FinishMaintenanceJobCommandBuilder()
                .withJobId(jobId)
                .withActualStartTime(actualStartTime)
                .withActualEndTime(actualEndTime)
                .build();

        MessagePublisher messagePublisherMock = mock(MessagePublisher.class);
        EventSourceRepository<WorkshopPlanning> repoMock = mock(EventSourceRepository.class);

        when(repoMock.getById(workshopPlanningId)).thenReturn(null);

        FinishMaintenanceJobCommandHandler sut = new FinishMaintenanceJobCommandHandler(messagePublisherMock, repoMock);

        // act
        WorkshopPlanning result = sut.handleCommand(date, command);

        // assert
        verifyNoMoreInteractions(messagePublisherMock);
        verify(repoMock).getById(workshopPlanningId);
        verifyNoMoreInteractions(repoMock);
        assertThat(result).isNull();
    }
}
