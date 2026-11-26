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
import nl.pitstop.invoiceservice.events.CustomerRegistered;
import nl.pitstop.invoiceservice.repositories.InvoiceRepository;
import nl.pitstop.invoiceservice.testdatabuilders.CustomerRegisteredEventBuilder;
import org.junit.jupiter.api.Test;

class HandleCustomerRegisteredTests {

    @Test
    void handleMessage_With_CustomerRegistered_Should_Register_Customer_In_Repository() {
        // arrange
        CustomerRegisteredEventBuilder builder = new CustomerRegisteredEventBuilder();
        CustomerRegistered ev = builder.build();
        String json = MessageSerializer.serialize(ev);

        MessageHandler messageHandlerMock = mock(MessageHandler.class);
        InvoiceRepository repoMock = mock(InvoiceRepository.class);
        EmailCommunicator emailMock = mock(EmailCommunicator.class);

        InvoiceWorker sut = new InvoiceWorker(messageHandlerMock, repoMock, emailMock, Clock.systemDefaultZone());

        // act
        sut.handleMessage("CustomerRegistered", json);

        // assert
        verify(repoMock).registerCustomer(argThat(c ->
                c.customerId().equals(builder.getCustomerId()) &&
                c.name().equals(builder.getName()) &&
                c.address().equals(builder.getAddress()) &&
                c.postalCode().equals(builder.getPostalCode()) &&
                c.city().equals(builder.getCity())));
        verifyNoMoreInteractions(repoMock);
        verifyNoInteractions(emailMock);
    }
}
