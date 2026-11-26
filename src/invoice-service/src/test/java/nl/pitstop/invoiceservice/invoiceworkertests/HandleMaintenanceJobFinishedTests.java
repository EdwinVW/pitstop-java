package nl.pitstop.invoiceservice.invoiceworkertests;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import java.time.Clock;

import nl.pitstop.infrastructure.messaging.MessageHandler;
import nl.pitstop.infrastructure.messaging.MessageSerializer;
import nl.pitstop.invoiceservice.InvoiceWorker;
import nl.pitstop.invoiceservice.communicationchannels.EmailCommunicator;
import nl.pitstop.invoiceservice.events.MaintenanceJobFinished;
import nl.pitstop.invoiceservice.repositories.InvoiceRepository;
import nl.pitstop.invoiceservice.testdatabuilders.MaintenanceJobFinishedEventBuilder;
import org.junit.jupiter.api.Test;

class HandleMaintenanceJobFinishedTests {

    @Test
    void handleMessage_With_MaintenanceJobFinished_Should_Mark_Job_As_Finished_In_Repository() {
        // arrange
        MaintenanceJobFinishedEventBuilder builder = new MaintenanceJobFinishedEventBuilder();
        MaintenanceJobFinished ev = builder.build();
        String json = MessageSerializer.serialize(ev);

        MessageHandler messageHandlerMock = mock(MessageHandler.class);
        InvoiceRepository repoMock = mock(InvoiceRepository.class);
        EmailCommunicator emailMock = mock(EmailCommunicator.class);

        InvoiceWorker sut = new InvoiceWorker(messageHandlerMock, repoMock, emailMock, Clock.systemDefaultZone());

        // act
        sut.handleMessage("MaintenanceJobFinished", json);

        // assert
        verify(repoMock).markMaintenanceJobAsFinished(
                eq(builder.getJobId()),
                eq(builder.getStartTime()),
                eq(builder.getEndTime()));
        verifyNoMoreInteractions(repoMock);
        verifyNoInteractions(emailMock);
    }
}
