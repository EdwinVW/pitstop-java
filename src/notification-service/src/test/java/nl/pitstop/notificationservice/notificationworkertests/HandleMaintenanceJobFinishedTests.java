package nl.pitstop.notificationservice.notificationworkertests;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import java.time.Clock;

import nl.pitstop.infrastructure.messaging.MessageHandler;
import nl.pitstop.infrastructure.messaging.MessageSerializer;
import nl.pitstop.notificationservice.NotificationWorker;
import nl.pitstop.notificationservice.events.MaintenanceJobFinished;
import nl.pitstop.notificationservice.notificationchannels.EmailNotifier;
import nl.pitstop.notificationservice.repositories.NotificationRepository;
import nl.pitstop.notificationservice.testdatabuilders.MaintenanceJobFinishedEventBuilder;
import org.junit.jupiter.api.Test;

class HandleMaintenanceJobFinishedTests {

    @Test
    void handleMessage_With_MaintenanceJobFinished_Should_Remove_Job_From_Repository() {
        // arrange
        MaintenanceJobFinishedEventBuilder builder = new MaintenanceJobFinishedEventBuilder();
        MaintenanceJobFinished ev = builder.build();
        String json = MessageSerializer.serialize(ev);

        MessageHandler messageHandlerMock = mock(MessageHandler.class);
        NotificationRepository repoMock = mock(NotificationRepository.class);
        EmailNotifier emailMock = mock(EmailNotifier.class);

        NotificationWorker sut = new NotificationWorker(messageHandlerMock, repoMock, emailMock, Clock.systemDefaultZone());

        // act
        sut.handleMessage("MaintenanceJobFinished", json);

        // assert
        verify(repoMock).removeMaintenanceJobs(argThat(ids -> ids.contains(builder.getJobId())));
        verifyNoMoreInteractions(repoMock);
        verifyNoInteractions(emailMock);
    }
}
