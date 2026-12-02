package nl.pitstop.invoiceservice.invoiceworkertests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import nl.pitstop.infrastructure.messaging.MessageHandler;
import nl.pitstop.infrastructure.messaging.MessageSerializer;
import nl.pitstop.invoiceservice.InvoiceWorker;
import nl.pitstop.invoiceservice.communicationchannels.Attachment;
import nl.pitstop.invoiceservice.communicationchannels.EmailCommunicator;
import nl.pitstop.invoiceservice.communicationchannels.MailMessage;
import nl.pitstop.invoiceservice.model.Customer;
import nl.pitstop.invoiceservice.model.Invoice;
import nl.pitstop.invoiceservice.model.MaintenanceJob;
import nl.pitstop.invoiceservice.repositories.InvoiceRepository;
import nl.pitstop.invoiceservice.testdatabuilders.CustomerBuilder;
import nl.pitstop.invoiceservice.testdatabuilders.DayHasPassedEventBuilder;
import nl.pitstop.invoiceservice.testdatabuilders.MaintenanceJobBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Tests of the exact output of the {@link InvoiceWorker}: the mail bodies, the composed mail and the stored
 * invoices, plus the edge cases of the amount calculation and the error handling.
 *
 * <p>The golden files in {@code src/test/resources/golden/} are the reviewed HTML bodies for the jobs and
 * customers in {@link #goldenJobs()} and {@link #goldenCustomer1()}/{@link #goldenCustomer2()}, at
 * 2026-11-26 13:50:00 (see docs/conventions.md, "Golden files"). The worker writes "\n" line
 * separators on every platform, and .gitattributes keeps the golden files LF on a Windows checkout.
 */
class InvoiceWorkerOutputTests {

    private static final LocalDateTime GOLDEN_NOW = LocalDateTime.of(2026, 11, 26, 13, 50, 0);
    private static final LocalDateTime DAY = LocalDateTime.of(2026, 11, 26, 0, 0);

    private MessageHandler messageHandlerMock;
    private InvoiceRepository repoMock;
    private EmailCommunicator emailMock;
    private String dayHasPassedJson;

    @BeforeEach
    void setUp() {
        messageHandlerMock = mock(MessageHandler.class);
        repoMock = mock(InvoiceRepository.class);
        emailMock = mock(EmailCommunicator.class);
        dayHasPassedJson = MessageSerializer.serialize(new DayHasPassedEventBuilder().build());
    }

    @Test
    void dayHasPassed_RendersTheGoldenMailBodies() throws IOException {
        // arrange
        when(repoMock.getMaintenanceJobsToBeInvoiced()).thenReturn(goldenJobs());
        when(repoMock.getCustomer(goldenCustomer1().customerId())).thenReturn(goldenCustomer1());
        when(repoMock.getCustomer(goldenCustomer2().customerId())).thenReturn(goldenCustomer2());
        InvoiceWorker sut = workerAt(GOLDEN_NOW);

        // act
        sut.handleMessage("DayHasPassed", dayHasPassedJson);

        // assert: byte-for-byte the golden HTML (incl. null customer fields as empty lines, the non-ASCII name
        // and the HTML-encoded "<b>&</b>" from the job description)
        ArgumentCaptor<MailMessage> mails = ArgumentCaptor.forClass(MailMessage.class);
        verify(emailMock, times(2)).sendEmail(mails.capture());
        assertThat(mails.getAllValues().get(0).body()).isEqualTo(golden("invoice-body-1.html"));
        assertThat(mails.getAllValues().get(1).body()).isEqualTo(golden("invoice-body-2.html"));
    }

    @Test
    void dayHasPassed_ComposesTheMail() throws IOException {
        // arrange
        when(repoMock.getMaintenanceJobsToBeInvoiced()).thenReturn(goldenJobs().subList(0, 1));
        when(repoMock.getCustomer(goldenCustomer1().customerId())).thenReturn(goldenCustomer1());
        InvoiceWorker sut = workerAt(GOLDEN_NOW);

        // act
        sut.handleMessage("DayHasPassed", dayHasPassedJson);

        // assert
        ArgumentCaptor<MailMessage> mail = ArgumentCaptor.forClass(MailMessage.class);
        verify(emailMock).sendEmail(mail.capture());
        assertThat(mail.getValue().from()).isEqualTo("invoicing@pitstop.nl");
        assertThat(mail.getValue().to()).isEqualTo("pitstop@prestoprint.nl");
        assertThat(mail.getValue().subject()).isEqualTo("Pitstop Garage Invoice #20261126135000-3f8a");
        assertThat(mail.getValue().bodyHtml()).isTrue();
        assertThat(mail.getValue().attachments()).hasSize(1);
        Attachment banner = mail.getValue().attachments().getFirst();
        assertThat(banner.name()).isEqualTo("banner.jpg");
        assertThat(banner.contentId()).isEqualTo("banner.jpg");
        assertThat(banner.inline()).isTrue();
        try (InputStream expected = getClass().getResourceAsStream("/assets/banner.jpg")) {
            assertThat(banner.content()).isEqualTo(expected.readAllBytes());
        }
    }

    @Test
    void dayHasPassed_StoresTheExpectedInvoices() {
        // arrange
        when(repoMock.getMaintenanceJobsToBeInvoiced()).thenReturn(goldenJobs());
        when(repoMock.getCustomer(goldenCustomer1().customerId())).thenReturn(goldenCustomer1());
        when(repoMock.getCustomer(goldenCustomer2().customerId())).thenReturn(goldenCustomer2());
        InvoiceWorker sut = workerAt(GOLDEN_NOW);

        // act
        sut.handleMessage("DayHasPassed", dayHasPassedJson);

        // assert: the invoices that belong to the golden scenario
        ArgumentCaptor<Invoice> invoices = ArgumentCaptor.forClass(Invoice.class);
        verify(repoMock, times(2)).registerInvoice(invoices.capture());
        Invoice invoice1 = invoices.getAllValues().get(0);
        assertThat(invoice1.invoiceId()).isEqualTo("20261126135000-3f8a");
        assertThat(invoice1.invoiceDate()).isEqualTo(DAY);
        assertThat(invoice1.customerId()).isEqualTo("3f8a1c2e9b7d4e6fa0c5d3b2e1f4a6c7");
        assertThat(invoice1.amount()).isEqualTo(new BigDecimal("124.96")); // equals: also the scale (2)
        assertThat(invoice1.jobIds()).isEqualTo("0b6f1a5e-7c2d-4e8f-9a3b-5d4c6e7f8a9b|11111111-1111-1111-1111-111111111111|"
                + "22222222-2222-2222-2222-222222222222|33333333-3333-3333-3333-333333333333|44444444-4444-4444-4444-444444444444");
        assertThat(invoice1.specification()).isEqualTo("""
                26-11-2026 : Replace front brake pads on vehicle with license AB-123-C - Duration: 3.25 hour - Amount: &euro; 60.12
                26-11-2026 : Two hours exactly on vehicle with license AB-123-C - Duration: 2 hour - Amount: &euro; 37.00
                26-11-2026 : Twenty minutes on vehicle with license AB-123-C - Duration: 0.3333333333333333 hour - Amount: &euro; 6.17
                26-11-2026 : Three minutes (tie) on vehicle with license AB-123-C - Duration: 0.05 hour - Amount: &euro; 0.92
                26-11-2026 : Odd seconds on vehicle with license AB-123-C - Duration: 1.121388888888889 hour - Amount: &euro; 20.75
                """);
        Invoice invoice2 = invoices.getAllValues().get(1);
        assertThat(invoice2.invoiceId()).isEqualTo("20261126135000-b2c4");
        assertThat(invoice2.amount()).isEqualTo(new BigDecimal("27.75"));
        assertThat(invoice2.jobIds()).isEqualTo("55555555-5555-5555-5555-555555555555");
        // the specification is stored as HTML, so the job description is stored encoded
        assertThat(invoice2.specification()).isEqualTo("26-11-2026 : Oil change &lt;b&gt;&amp;&lt;/b&gt; check on vehicle "
                + "with license 12-XYZ-3 - Duration: 1.5 hour - Amount: &euro; 27.75\n");
    }

    @Test
    void dayHasPassed_HtmlCharactersInCustomerData_AreEncodedInTheMailBodyButNotInTheSubject() {
        // arrange: HTML characters in every customer field and in the first 4 characters of the customer id
        Customer customer = new CustomerBuilder()
                .withCustomerId("<&>'9b7d4e6fa0c5d3b2e1f4a6c7")
                .withName("Jan & \"Zonen\"")
                .withAddress("<script>alert(1)</script>")
                .withPostalCode("1234 <AB>")
                .withCity("'s-Hertogenbosch")
                .build();
        MaintenanceJob job = new MaintenanceJobBuilder().withCustomerId(customer.customerId())
                .withLicenseNumber("AB-<1>-C").build();
        when(repoMock.getMaintenanceJobsToBeInvoiced()).thenReturn(List.of(job));
        when(repoMock.getCustomer(customer.customerId())).thenReturn(customer);

        // act
        workerAt(GOLDEN_NOW).handleMessage("DayHasPassed", dayHasPassedJson);

        // assert
        ArgumentCaptor<MailMessage> mail = ArgumentCaptor.forClass(MailMessage.class);
        verify(emailMock).sendEmail(mail.capture());
        String body = mail.getValue().body();
        assertThat(body)
                .contains("\nJan &amp; &quot;Zonen&quot;<br/>\n")
                .contains("\n&lt;script&gt;alert(1)&lt;/script&gt;<br/>\n")
                .contains("\n1234 &lt;AB&gt;<br/>\n")
                .contains("\n&#39;s-Hertogenbosch<br/>\n")
                .contains("Dear Jan &amp; &quot;Zonen&quot;,<br/><br/>")
                .contains("with license AB-&lt;1&gt;-C - ")
                .contains(": 20261126135000-&lt;&amp;&gt;&#39;<br/>")
                .doesNotContain("<script>", "<&>", "<1>");
        // the subject is plain text (not HTML), so the invoice id is not encoded there
        assertThat(mail.getValue().subject()).isEqualTo("Pitstop Garage Invoice #20261126135000-<&>'");
    }

    @Test
    void dayHasPassed_SampleJobOf3Hours15Minutes_IsRoundedHalfToEven() {
        // arrange: the contracts/samples job, finished 08:15-11:30 = 3.25 h; 3.25 x 18.50 = 60.125
        Customer customer = goldenCustomer1();
        when(repoMock.getMaintenanceJobsToBeInvoiced()).thenReturn(goldenJobs().subList(0, 1));
        when(repoMock.getCustomer(customer.customerId())).thenReturn(customer);
        InvoiceWorker sut = workerAt(GOLDEN_NOW);

        // act
        sut.handleMessage("DayHasPassed", dayHasPassedJson);

        // assert: banker's rounding (HALF_EVEN) gives 60.12; HALF_UP would give 60.13
        ArgumentCaptor<Invoice> invoice = ArgumentCaptor.forClass(Invoice.class);
        verify(repoMock).registerInvoice(invoice.capture());
        assertThat(invoice.getValue().amount()).isEqualTo(new BigDecimal("60.12"));
    }

    @Test
    void invoiceId_UsesTwentyFourHourClockAndFirst4CharactersOfCustomerId() {
        // arrange: the same customer invoiced at 01:05:09 and at 13:05:09
        Customer customer = new CustomerBuilder().withCustomerId("3f8a1c2e9b7d4e6fa0c5d3b2e1f4a6c7").build();
        MaintenanceJob job = new MaintenanceJobBuilder().withCustomerId(customer.customerId()).build();
        when(repoMock.getMaintenanceJobsToBeInvoiced()).thenReturn(List.of(job));
        when(repoMock.getCustomer(customer.customerId())).thenReturn(customer);

        // act
        workerAt(LocalDateTime.of(2026, 11, 26, 1, 5, 9)).handleMessage("DayHasPassed", dayHasPassedJson);
        workerAt(LocalDateTime.of(2026, 11, 26, 13, 5, 9)).handleMessage("DayHasPassed", dayHasPassedJson);

        // assert: the morning and the afternoon invoice get different ids
        ArgumentCaptor<Invoice> invoices = ArgumentCaptor.forClass(Invoice.class);
        verify(repoMock, times(2)).registerInvoice(invoices.capture());
        assertThat(invoices.getAllValues()).extracting(Invoice::invoiceId)
                .containsExactly("20261126010509-3f8a", "20261126130509-3f8a");
        assertThat(invoices.getAllValues()).extracting(Invoice::invoiceDate).containsOnly(DAY);
    }

    @Test
    void dayHasPassed_CustomerIdShorterThan4Characters_UsesTheWholeCustomerIdInTheInvoiceId() {
        // arrange
        Customer customer = new CustomerBuilder().withCustomerId("abc").build();
        MaintenanceJob job = new MaintenanceJobBuilder().withCustomerId(customer.customerId()).build();
        when(repoMock.getMaintenanceJobsToBeInvoiced()).thenReturn(List.of(job));
        when(repoMock.getCustomer(customer.customerId())).thenReturn(customer);

        // act
        boolean acked = workerAt(GOLDEN_NOW).handleMessage("DayHasPassed", dayHasPassedJson);

        // assert: the invoice is mailed and stored as usual
        assertThat(acked).isTrue();
        verify(emailMock).sendEmail(any());
        ArgumentCaptor<Invoice> invoice = ArgumentCaptor.forClass(Invoice.class);
        verify(repoMock).registerInvoice(invoice.capture());
        assertThat(invoice.getValue().invoiceId()).isEqualTo("20261126135000-abc");
    }

    @Test
    void dayHasPassed_UnknownCustomer_AbortsTheRunForAllLaterCustomers() {
        // arrange: the first group's customer is unknown (GetCustomerAsync returns null)
        Customer known = new CustomerBuilder().build();
        MaintenanceJob orphan = new MaintenanceJobBuilder().build();
        MaintenanceJob job = new MaintenanceJobBuilder().withCustomerId(known.customerId()).build();
        when(repoMock.getMaintenanceJobsToBeInvoiced()).thenReturn(List.of(orphan, job));
        when(repoMock.getCustomer(known.customerId())).thenReturn(known);

        // act
        boolean acked = workerAt(GOLDEN_NOW).handleMessage("DayHasPassed", dayHasPassedJson);

        // assert: NullPointerException on the unknown customer, caught and
        // acked; the known customer is not invoiced either
        assertThat(acked).isTrue();
        verify(repoMock, never()).getCustomer(known.customerId());
        verifyNoInteractions(emailMock);
        verify(repoMock, never()).registerInvoice(any());
    }

    @Test
    void dayHasPassed_MailIsSentBeforeTheInvoiceIsStored_AndAStoreFailureSkipsLaterCustomers_Q27() {
        // arrange: storing the first invoice fails (e.g. an invoice-id collision or an amount that overflows its column)
        Customer customer1 = new CustomerBuilder().build();
        Customer customer2 = new CustomerBuilder().build();
        MaintenanceJob job1 = new MaintenanceJobBuilder().withCustomerId(customer1.customerId()).build();
        MaintenanceJob job2 = new MaintenanceJobBuilder().withCustomerId(customer2.customerId()).build();
        when(repoMock.getMaintenanceJobsToBeInvoiced()).thenReturn(List.of(job1, job2));
        when(repoMock.getCustomer(customer1.customerId())).thenReturn(customer1);
        when(repoMock.getCustomer(customer2.customerId())).thenReturn(customer2);
        doThrow(new DataIntegrityViolationException("Arithmetic overflow")).when(repoMock).registerInvoice(any());

        // act
        boolean acked = workerAt(GOLDEN_NOW).handleMessage("DayHasPassed", dayHasPassedJson);

        // assert: the mail went out first, then the store failed; customer 2 got nothing
        assertThat(acked).isTrue();
        InOrder order = inOrder(emailMock, repoMock);
        order.verify(emailMock).sendEmail(any());
        order.verify(repoMock).registerInvoice(any());
        verify(emailMock, times(1)).sendEmail(any());
        verify(repoMock, never()).getCustomer(customer2.customerId());
    }

    @Test
    void handleMessage_InvalidJson_IsLoggedAndAcked_Q14() {
        // act
        boolean acked = workerAt(GOLDEN_NOW).handleMessage("DayHasPassed", "this is not json");

        // assert
        assertThat(acked).isTrue();
        verifyNoInteractions(repoMock, emailMock);
    }

    @Test
    void handleMessage_UnknownMessageType_IsAckedAndIgnored() {
        // act
        boolean acked = workerAt(GOLDEN_NOW).handleMessage("VehicleRegistered", "{\"licenseNumber\":\"AB-123-C\"}");

        // assert
        assertThat(acked).isTrue();
        verifyNoInteractions(repoMock, emailMock);
    }

    @Test
    void startAndStop_DelegateToTheMessageHandler() {
        // arrange
        InvoiceWorker sut = workerAt(GOLDEN_NOW);

        // act + assert
        sut.start();
        verify(messageHandlerMock).start(sut);
        assertThat(sut.isRunning()).isTrue();
        sut.stop();
        verify(messageHandlerMock).stop();
        assertThat(sut.isRunning()).isFalse();
    }

    private InvoiceWorker workerAt(LocalDateTime now) {
        Clock clock = Clock.fixed(now.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        return new InvoiceWorker(messageHandlerMock, repoMock, emailMock, clock);
    }

    /** The jobs of the golden scenario, in the order the repository returns them. */
    private static List<MaintenanceJob> goldenJobs() {
        String customer1 = goldenCustomer1().customerId();
        String customer2 = goldenCustomer2().customerId();
        return List.of(
                finishedJob("0b6f1a5e-7c2d-4e8f-9a3b-5d4c6e7f8a9b", customer1, "AB-123-C", "Replace front brake pads",
                        DAY.plusHours(8).plusMinutes(15), DAY.plusHours(11).plusMinutes(30)),
                finishedJob("11111111-1111-1111-1111-111111111111", customer1, "AB-123-C", "Two hours exactly",
                        DAY.plusHours(13), DAY.plusHours(15)),
                finishedJob("22222222-2222-2222-2222-222222222222", customer1, "AB-123-C", "Twenty minutes",
                        DAY.plusHours(15), DAY.plusHours(15).plusMinutes(20)),
                finishedJob("33333333-3333-3333-3333-333333333333", customer1, "AB-123-C", "Three minutes (tie)",
                        DAY.plusHours(16), DAY.plusHours(16).plusMinutes(3)),
                finishedJob("44444444-4444-4444-4444-444444444444", customer1, "AB-123-C", "Odd seconds",
                        DAY.plusHours(16).plusMinutes(10), DAY.plusHours(17).plusMinutes(17).plusSeconds(17)),
                finishedJob("55555555-5555-5555-5555-555555555555", customer2, "12-XYZ-3", "Oil change <b>&</b> check",
                        DAY.plusHours(9), DAY.plusHours(10).plusMinutes(30)));
    }

    private static Customer goldenCustomer1() {
        return new Customer("3f8a1c2e9b7d4e6fa0c5d3b2e1f4a6c7", "Jan Jansen", "Hoofdstraat 1", "1234 AB", "Amsterdam");
    }

    private static Customer goldenCustomer2() {
        return new Customer("b2c4e6f8a0b2c4e6f8a0b2c4e6f8a0b2", "Zoë Müller", null, null, null);
    }

    private static MaintenanceJob finishedJob(String jobId, String customerId, String licenseNumber, String description,
            LocalDateTime start, LocalDateTime end) {
        return new MaintenanceJob(jobId, licenseNumber, customerId, description, start, end, true, false);
    }

    private String golden(String fileName) throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/golden/" + fileName)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
