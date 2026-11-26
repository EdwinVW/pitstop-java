package nl.pitstop.invoiceservice.invoiceworkertests;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import java.time.Clock;

import nl.pitstop.infrastructure.messaging.MessageHandler;
import nl.pitstop.infrastructure.messaging.MessageSerializer;
import nl.pitstop.invoiceservice.InvoiceWorker;
import nl.pitstop.invoiceservice.communicationchannels.EmailCommunicator;
import nl.pitstop.invoiceservice.events.MaintenanceJobPlanned;
import nl.pitstop.invoiceservice.repositories.InvoiceRepository;
import nl.pitstop.invoiceservice.testdatabuilders.MaintenanceJobPlannedEventBuilder;
import org.junit.jupiter.api.Test;

class HandleMaintenanceJobPlannedTests {

    @Test
    void handleMessage_With_MaintenanceJobPlanned_Should_Register_Job_In_Repository() {
        // arrange
        MaintenanceJobPlannedEventBuilder builder = new MaintenanceJobPlannedEventBuilder();
        MaintenanceJobPlanned ev = builder.build();
        String json = MessageSerializer.serialize(ev);

        MessageHandler messageHandlerMock = mock(MessageHandler.class);
        InvoiceRepository repoMock = mock(InvoiceRepository.class);
        EmailCommunicator emailMock = mock(EmailCommunicator.class);

        InvoiceWorker sut = new InvoiceWorker(messageHandlerMock, repoMock, emailMock, Clock.systemDefaultZone());

        // act
        sut.handleMessage("MaintenanceJobPlanned", json);

        // assert
        verify(repoMock).registerMaintenanceJob(argThat(j ->
                j.jobId().equals(builder.getJobId()) &&
                j.customerId().equals(builder.getCustomerId()) &&
                j.licenseNumber().equals(builder.getLicenseNumber()) &&
                j.description().equals(builder.getDescription())));
        verifyNoMoreInteractions(repoMock);
        verifyNoInteractions(emailMock);
    }
}
