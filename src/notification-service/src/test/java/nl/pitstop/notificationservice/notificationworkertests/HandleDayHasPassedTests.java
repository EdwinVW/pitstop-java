package nl.pitstop.notificationservice.notificationworkertests;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import nl.pitstop.infrastructure.messaging.MessageHandler;
import nl.pitstop.infrastructure.messaging.MessageSerializer;
import nl.pitstop.notificationservice.NotificationWorker;
import nl.pitstop.notificationservice.model.Customer;
import nl.pitstop.notificationservice.model.MaintenanceJob;
import nl.pitstop.notificationservice.notificationchannels.EmailNotifier;
import nl.pitstop.notificationservice.repositories.NotificationRepository;
import nl.pitstop.notificationservice.testdatabuilders.CustomerBuilder;
import nl.pitstop.notificationservice.testdatabuilders.DayHasPassedEventBuilder;
import nl.pitstop.notificationservice.testdatabuilders.MaintenanceJobBuilder;
import org.junit.jupiter.api.Test;

/*
 * Every expected call is a stub (when the call returns a value) plus a verify(...) with the same argument
 * matchers; verifyNoMoreInteractions(...) (or verifyNoInteractions(...) for a mock without stubs) makes sure
 * nothing else happens.
 */
class HandleDayHasPassedTests {

    @Test
    void handleMessage_With_DayHasPassed_And_No_Jobs_Today_Should_Not_Send_Any_Notification() {
        // arrange
        String json = MessageSerializer.serialize(new DayHasPassedEventBuilder().build());

        MessageHandler messageHandlerMock = mock(MessageHandler.class);
        NotificationRepository repoMock = mock(NotificationRepository.class);
        EmailNotifier emailMock = mock(EmailNotifier.class);

        when(repoMock.getMaintenanceJobsForToday(any())).thenReturn(List.of());

        NotificationWorker sut = new NotificationWorker(messageHandlerMock, repoMock, emailMock, Clock.systemDefaultZone());

        // act
        sut.handleMessage("DayHasPassed", json);

        // assert
        verify(repoMock).getMaintenanceJobsForToday(any());
        verifyNoMoreInteractions(repoMock);
        verifyNoInteractions(emailMock);
    }

    @Test
    void handleMessage_With_DayHasPassed_And_One_Job_Should_Send_Notification_And_Remove_Job() {
        // arrange
        String json = MessageSerializer.serialize(new DayHasPassedEventBuilder().build());

        CustomerBuilder customerBuilder = new CustomerBuilder();
        Customer customer = customerBuilder.build();

        MaintenanceJob job = new MaintenanceJobBuilder()
                .withCustomerId(customer.customerId())
                .withStartTime(LocalDate.now().atStartOfDay().plusHours(8))
                .build();

        MessageHandler messageHandlerMock = mock(MessageHandler.class);
        NotificationRepository repoMock = mock(NotificationRepository.class);
        EmailNotifier emailMock = mock(EmailNotifier.class);

        when(repoMock.getMaintenanceJobsForToday(any())).thenReturn(List.of(job));
        when(repoMock.getCustomer(customer.customerId())).thenReturn(customer);

        NotificationWorker sut = new NotificationWorker(messageHandlerMock, repoMock, emailMock, Clock.systemDefaultZone());

        // act
        sut.handleMessage("DayHasPassed", json);

        // assert
        verify(repoMock).getMaintenanceJobsForToday(any());
        verify(repoMock).getCustomer(customer.customerId());
        verify(repoMock).removeMaintenanceJobs(argThat(ids -> ids.contains(job.jobId())));
        verifyNoMoreInteractions(repoMock);
        verify(emailMock).sendEmail(
                eq(customer.emailAddress()),
                eq("noreply@pitstop.nl"),
                eq("Vehicle maintenance reminder"),
                argThat(body ->
                        body.contains(customer.name()) &&
                        body.contains(job.licenseNumber()) &&
                        body.contains(job.description())));
        verifyNoMoreInteractions(emailMock);
    }

    @Test
    void handleMessage_With_DayHasPassed_And_Multiple_Jobs_For_Same_Customer_Should_Send_One_Notification() {
        // arrange
        String json = MessageSerializer.serialize(new DayHasPassedEventBuilder().build());

        CustomerBuilder customerBuilder = new CustomerBuilder();
        Customer customer = customerBuilder.build();

        MaintenanceJob job1 = new MaintenanceJobBuilder()
                .withCustomerId(customer.customerId())
                .withStartTime(LocalDate.now().atStartOfDay().plusHours(8))
                .build();

        MaintenanceJob job2 = new MaintenanceJobBuilder()
                .withCustomerId(customer.customerId())
                .withStartTime(LocalDate.now().atStartOfDay().plusHours(13))
                .build();

        MessageHandler messageHandlerMock = mock(MessageHandler.class);
        NotificationRepository repoMock = mock(NotificationRepository.class);
        EmailNotifier emailMock = mock(EmailNotifier.class);

        when(repoMock.getMaintenanceJobsForToday(any())).thenReturn(List.of(job1, job2));
        when(repoMock.getCustomer(customer.customerId())).thenReturn(customer);

        NotificationWorker sut = new NotificationWorker(messageHandlerMock, repoMock, emailMock, Clock.systemDefaultZone());

        // act
        sut.handleMessage("DayHasPassed", json);

        // assert
        verify(repoMock).getMaintenanceJobsForToday(any());
        verify(repoMock).getCustomer(customer.customerId());
        verify(repoMock).removeMaintenanceJobs(argThat(ids ->
                ids.contains(job1.jobId()) && ids.contains(job2.jobId())));
        verifyNoMoreInteractions(repoMock);
        // Only one email for both jobs
        verify(emailMock).sendEmail(
                eq(customer.emailAddress()),
                anyString(),
                anyString(),
                argThat(body ->
                        body.contains(job1.licenseNumber()) &&
                        body.contains(job2.licenseNumber())));
        verifyNoMoreInteractions(emailMock);
    }

    @Test
    void handleMessage_With_DayHasPassed_And_Jobs_For_Different_Customers_Should_Send_Separate_Notifications() {
        // arrange
        String json = MessageSerializer.serialize(new DayHasPassedEventBuilder().build());

        Customer customer1 = new CustomerBuilder().build();
        Customer customer2 = new CustomerBuilder().build();

        MaintenanceJob job1 = new MaintenanceJobBuilder()
                .withCustomerId(customer1.customerId())
                .withStartTime(LocalDate.now().atStartOfDay().plusHours(8))
                .build();

        MaintenanceJob job2 = new MaintenanceJobBuilder()
                .withCustomerId(customer2.customerId())
                .withStartTime(LocalDate.now().atStartOfDay().plusHours(9))
                .build();

        MessageHandler messageHandlerMock = mock(MessageHandler.class);
        NotificationRepository repoMock = mock(NotificationRepository.class);
        EmailNotifier emailMock = mock(EmailNotifier.class);

        when(repoMock.getMaintenanceJobsForToday(any())).thenReturn(List.of(job1, job2));
        when(repoMock.getCustomer(customer1.customerId())).thenReturn(customer1);
        when(repoMock.getCustomer(customer2.customerId())).thenReturn(customer2);

        NotificationWorker sut = new NotificationWorker(messageHandlerMock, repoMock, emailMock, Clock.systemDefaultZone());

        // act
        sut.handleMessage("DayHasPassed", json);

        // assert
        verify(repoMock).getMaintenanceJobsForToday(any());
        verify(repoMock).getCustomer(customer1.customerId());
        verify(repoMock).getCustomer(customer2.customerId());
        verify(repoMock).removeMaintenanceJobs(argThat(ids -> ids.contains(job1.jobId())));
        verify(repoMock).removeMaintenanceJobs(argThat(ids -> ids.contains(job2.jobId())));
        verifyNoMoreInteractions(repoMock);
        // Two separate emails: one per customer
        verify(emailMock, times(2)).sendEmail(anyString(), anyString(), anyString(), anyString());
        verifyNoMoreInteractions(emailMock);
    }
}
