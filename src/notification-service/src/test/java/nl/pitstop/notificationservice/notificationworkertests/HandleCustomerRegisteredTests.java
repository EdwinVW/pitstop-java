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
import nl.pitstop.notificationservice.events.CustomerRegistered;
import nl.pitstop.notificationservice.notificationchannels.EmailNotifier;
import nl.pitstop.notificationservice.repositories.NotificationRepository;
import nl.pitstop.notificationservice.testdatabuilders.CustomerRegisteredEventBuilder;
import org.junit.jupiter.api.Test;

class HandleCustomerRegisteredTests {

    @Test
    void handleMessage_With_CustomerRegistered_Should_Register_Customer_In_Repository() {
        // arrange
        CustomerRegisteredEventBuilder builder = new CustomerRegisteredEventBuilder();
        CustomerRegistered ev = builder.build();
        String json = MessageSerializer.serialize(ev);

        MessageHandler messageHandlerMock = mock(MessageHandler.class);
        NotificationRepository repoMock = mock(NotificationRepository.class);
        EmailNotifier emailMock = mock(EmailNotifier.class);

        NotificationWorker sut = new NotificationWorker(messageHandlerMock, repoMock, emailMock, Clock.systemDefaultZone());

        // act
        sut.handleMessage("CustomerRegistered", json);

        // assert
        verify(repoMock).registerCustomer(argThat(c ->
                c.customerId().equals(builder.getCustomerId()) &&
                c.name().equals(builder.getName()) &&
                c.telephoneNumber().equals(builder.getTelephoneNumber()) &&
                c.emailAddress().equals(builder.getEmailAddress())));
        verifyNoMoreInteractions(repoMock);
        verifyNoInteractions(emailMock);
    }
}
