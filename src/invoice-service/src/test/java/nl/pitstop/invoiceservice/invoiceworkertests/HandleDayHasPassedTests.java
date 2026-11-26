package nl.pitstop.invoiceservice.invoiceworkertests;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import nl.pitstop.infrastructure.messaging.MessageHandler;
import nl.pitstop.infrastructure.messaging.MessageSerializer;
import nl.pitstop.invoiceservice.InvoiceWorker;
import nl.pitstop.invoiceservice.communicationchannels.EmailCommunicator;
import nl.pitstop.invoiceservice.model.Customer;
import nl.pitstop.invoiceservice.model.MaintenanceJob;
import nl.pitstop.invoiceservice.repositories.InvoiceRepository;
import nl.pitstop.invoiceservice.testdatabuilders.CustomerBuilder;
import nl.pitstop.invoiceservice.testdatabuilders.DayHasPassedEventBuilder;
import nl.pitstop.invoiceservice.testdatabuilders.MaintenanceJobBuilder;
import org.junit.jupiter.api.Test;

/*
 * Every expected call is a stub (when the call returns a value) plus a verify(...) with the same argument
 * matchers; verifyNoMoreInteractions(...) (or verifyNoInteractions(...) for a mock without stubs) makes sure
 * nothing else happens. The amount check ignores the scale, hence compareTo.
 */
class HandleDayHasPassedTests {

    @Test
    void handleMessage_With_DayHasPassed_And_No_Uninvoiced_Jobs_Should_Not_Send_Any_Invoice() {
        // arrange
        String json = MessageSerializer.serialize(new DayHasPassedEventBuilder().build());

        MessageHandler messageHandlerMock = mock(MessageHandler.class);
        InvoiceRepository repoMock = mock(InvoiceRepository.class);
        EmailCommunicator emailMock = mock(EmailCommunicator.class);

        when(repoMock.getMaintenanceJobsToBeInvoiced()).thenReturn(List.of());

        InvoiceWorker sut = new InvoiceWorker(messageHandlerMock, repoMock, emailMock, Clock.systemDefaultZone());

        // act
        sut.handleMessage("DayHasPassed", json);

        // assert
        verify(repoMock).getMaintenanceJobsToBeInvoiced();
        verifyNoMoreInteractions(repoMock);
        verifyNoInteractions(emailMock);
    }

    @Test
    void handleMessage_With_DayHasPassed_And_One_Uninvoiced_Job_Should_Send_Invoice_And_Register_It() {
        // arrange
        String json = MessageSerializer.serialize(new DayHasPassedEventBuilder().build());

        CustomerBuilder customerBuilder = new CustomerBuilder();
        Customer customer = customerBuilder.build();

        MaintenanceJob job = new MaintenanceJobBuilder()
                .withCustomerId(customer.customerId())
                .withStartTime(LocalDate.now().atStartOfDay().plusHours(8))
                .withEndTime(LocalDate.now().atStartOfDay().plusHours(10))
                .build();

        MessageHandler messageHandlerMock = mock(MessageHandler.class);
        InvoiceRepository repoMock = mock(InvoiceRepository.class);
        EmailCommunicator emailMock = mock(EmailCommunicator.class);

        when(repoMock.getMaintenanceJobsToBeInvoiced()).thenReturn(List.of(job));
        when(repoMock.getCustomer(customer.customerId())).thenReturn(customer);

        InvoiceWorker sut = new InvoiceWorker(messageHandlerMock, repoMock, emailMock, Clock.systemDefaultZone());

        // act
        sut.handleMessage("DayHasPassed", json);

        // assert
        verify(repoMock).getMaintenanceJobsToBeInvoiced();
        verify(repoMock).getCustomer(customer.customerId());
        verify(repoMock).registerInvoice(argThat(i ->
                i.customerId().equals(customer.customerId()) &&
                i.jobIds().equals(job.jobId()) &&
                // 2 hours at €18.50/hour = €37.00
                i.amount().compareTo(new BigDecimal("37.00")) == 0));
        verifyNoMoreInteractions(repoMock);
        verify(emailMock).sendEmail(any());
        verifyNoMoreInteractions(emailMock);
    }

    @Test
    void handleMessage_With_DayHasPassed_And_Multiple_Jobs_For_Same_Customer_Should_Send_One_Invoice_Covering_All_Jobs() {
        // arrange
        String json = MessageSerializer.serialize(new DayHasPassedEventBuilder().build());

        CustomerBuilder customerBuilder = new CustomerBuilder();
        Customer customer = customerBuilder.build();

        MaintenanceJob job1 = new MaintenanceJobBuilder()
                .withCustomerId(customer.customerId())
                .withStartTime(LocalDate.now().atStartOfDay().plusHours(8))
                .withEndTime(LocalDate.now().atStartOfDay().plusHours(10))
                .build();

        MaintenanceJob job2 = new MaintenanceJobBuilder()
                .withCustomerId(customer.customerId())
                .withStartTime(LocalDate.now().atStartOfDay().plusHours(13))
                .withEndTime(LocalDate.now().atStartOfDay().plusHours(14))
                .build();

        MessageHandler messageHandlerMock = mock(MessageHandler.class);
        InvoiceRepository repoMock = mock(InvoiceRepository.class);
        EmailCommunicator emailMock = mock(EmailCommunicator.class);

        when(repoMock.getMaintenanceJobsToBeInvoiced()).thenReturn(List.of(job1, job2));
        when(repoMock.getCustomer(customer.customerId())).thenReturn(customer);

        InvoiceWorker sut = new InvoiceWorker(messageHandlerMock, repoMock, emailMock, Clock.systemDefaultZone());

        // act
        sut.handleMessage("DayHasPassed", json);

        // assert
        verify(repoMock).getMaintenanceJobsToBeInvoiced();
        verify(repoMock).getCustomer(customer.customerId());
        verify(repoMock).registerInvoice(argThat(i ->
                i.customerId().equals(customer.customerId()) &&
                // Both job IDs joined with a pipe
                i.jobIds().equals(job1.jobId() + "|" + job2.jobId()) &&
                // job1: 2h × €18.50 = €37.00, job2: 1h × €18.50 = €18.50 → total: €55.50
                i.amount().compareTo(new BigDecimal("55.50")) == 0));
        verifyNoMoreInteractions(repoMock);
        // One email and one invoice registration: one call each
        verify(emailMock).sendEmail(any());
        verifyNoMoreInteractions(emailMock);
    }

    @Test
    void handleMessage_With_DayHasPassed_And_Jobs_For_Different_Customers_Should_Send_Separate_Invoices_Per_Customer() {
        // arrange
        String json = MessageSerializer.serialize(new DayHasPassedEventBuilder().build());

        Customer customer1 = new CustomerBuilder().build();
        Customer customer2 = new CustomerBuilder().build();

        MaintenanceJob job1 = new MaintenanceJobBuilder()
                .withCustomerId(customer1.customerId())
                .withStartTime(LocalDate.now().atStartOfDay().plusHours(8))
                .withEndTime(LocalDate.now().atStartOfDay().plusHours(10))
                .build();

        MaintenanceJob job2 = new MaintenanceJobBuilder()
                .withCustomerId(customer2.customerId())
                .withStartTime(LocalDate.now().atStartOfDay().plusHours(9))
                .withEndTime(LocalDate.now().atStartOfDay().plusHours(11))
                .build();

        MessageHandler messageHandlerMock = mock(MessageHandler.class);
        InvoiceRepository repoMock = mock(InvoiceRepository.class);
        EmailCommunicator emailMock = mock(EmailCommunicator.class);

        when(repoMock.getMaintenanceJobsToBeInvoiced()).thenReturn(List.of(job1, job2));
        when(repoMock.getCustomer(customer1.customerId())).thenReturn(customer1);
        when(repoMock.getCustomer(customer2.customerId())).thenReturn(customer2);

        InvoiceWorker sut = new InvoiceWorker(messageHandlerMock, repoMock, emailMock, Clock.systemDefaultZone());

        // act
        sut.handleMessage("DayHasPassed", json);

        // assert
        verify(repoMock).getMaintenanceJobsToBeInvoiced();
        verify(repoMock).getCustomer(customer1.customerId());
        verify(repoMock).getCustomer(customer2.customerId());
        verify(repoMock).registerInvoice(argThat(i -> i.customerId().equals(customer1.customerId())));
        verify(repoMock).registerInvoice(argThat(i -> i.customerId().equals(customer2.customerId())));
        verifyNoMoreInteractions(repoMock);
        // Two separate emails: one per customer
        verify(emailMock, times(2)).sendEmail(any());
        verifyNoMoreInteractions(emailMock);
    }
}
