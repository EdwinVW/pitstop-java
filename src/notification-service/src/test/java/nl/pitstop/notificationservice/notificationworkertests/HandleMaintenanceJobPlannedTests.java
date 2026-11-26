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
import nl.pitstop.notificationservice.events.MaintenanceJobPlanned;
import nl.pitstop.notificationservice.notificationchannels.EmailNotifier;
import nl.pitstop.notificationservice.repositories.NotificationRepository;
import nl.pitstop.notificationservice.testdatabuilders.MaintenanceJobPlannedEventBuilder;
import org.junit.jupiter.api.Test;

class HandleMaintenanceJobPlannedTests {

    @Test
    void handleMessage_With_MaintenanceJobPlanned_Should_Register_Job_In_Repository() {
        // arrange
        MaintenanceJobPlannedEventBuilder builder = new MaintenanceJobPlannedEventBuilder();
        MaintenanceJobPlanned ev = builder.build();
        String json = MessageSerializer.serialize(ev);

        MessageHandler messageHandlerMock = mock(MessageHandler.class);
        NotificationRepository repoMock = mock(NotificationRepository.class);
        EmailNotifier emailMock = mock(EmailNotifier.class);

        NotificationWorker sut = new NotificationWorker(messageHandlerMock, repoMock, emailMock, Clock.systemDefaultZone());

        // act
        sut.handleMessage("MaintenanceJobPlanned", json);

        // assert
        verify(repoMock).registerMaintenanceJob(argThat(j ->
                j.jobId().equals(builder.getJobId().toString()) &&
                j.customerId().equals(builder.getCustomerId()) &&
                j.licenseNumber().equals(builder.getLicenseNumber()) &&
                j.description().equals(builder.getDescription())));
        verifyNoMoreInteractions(repoMock);
        verifyNoInteractions(emailMock);
    }
}
