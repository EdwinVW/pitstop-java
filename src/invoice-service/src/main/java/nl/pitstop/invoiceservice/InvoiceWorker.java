package nl.pitstop.invoiceservice;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import nl.pitstop.infrastructure.messaging.MessageHandler;
import nl.pitstop.infrastructure.messaging.MessageHandlerCallback;
import nl.pitstop.infrastructure.messaging.MessageSerializer;
import nl.pitstop.invoiceservice.communicationchannels.Attachment;
import nl.pitstop.invoiceservice.communicationchannels.EmailCommunicator;
import nl.pitstop.invoiceservice.communicationchannels.MailMessage;
import nl.pitstop.invoiceservice.events.CustomerRegistered;
import nl.pitstop.invoiceservice.events.DayHasPassed;
import nl.pitstop.invoiceservice.events.MaintenanceJobFinished;
import nl.pitstop.invoiceservice.events.MaintenanceJobPlanned;
import nl.pitstop.invoiceservice.model.Customer;
import nl.pitstop.invoiceservice.model.Invoice;
import nl.pitstop.invoiceservice.model.MaintenanceJob;
import nl.pitstop.invoiceservice.repositories.InvoiceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * Keeps track of customers and their maintenance jobs, and on {@code DayHasPassed} sends one invoice per
 * customer for all finished jobs that have not been invoiced yet.
 *
 * <p>A {@link SmartLifecycle} bean and the {@code MessageHandlerCallback}: Spring calls {@link #start()} after
 * all beans are created (so after the repository has initialized the database), and {@link #stop()} on
 * shutdown.
 */
@Component
public class InvoiceWorker implements SmartLifecycle, MessageHandlerCallback {

    private static final Logger log = LoggerFactory.getLogger(InvoiceWorker.class);

    // Scale 2 on purpose: it determines the scale (and so the printed form) of the amounts.
    private static final BigDecimal HOURLY_RATE = new BigDecimal("18.50");

    // "HH": the 24-hour clock, so a morning and an afternoon invoice never share a timestamp.
    private static final DateTimeFormatter INVOICE_ID_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    // The number of customer-id characters in the invoice id (fewer when the customer id is shorter).
    private static final int INVOICE_ID_CUSTOMER_CHARS = 4;
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    // The number of 100 ns ticks in an hour (see totalHours).
    private static final double TICKS_PER_HOUR = 36_000_000_000.0;
    // Converting an hour count to a decimal keeps at most 15 significant digits (see toDecimal).
    private static final MathContext DOUBLE_TO_DECIMAL = new MathContext(15, RoundingMode.HALF_EVEN);

    // A resource in the jar.
    private static final String BANNER_RESOURCE = "assets/banner.jpg";

    private final MessageHandler messageHandler;
    private final InvoiceRepository repo;
    private final EmailCommunicator emailCommunicator;
    private final Clock clock;
    private volatile boolean running;

    public InvoiceWorker(MessageHandler messageHandler, InvoiceRepository repo, EmailCommunicator emailCommunicator,
            Clock clock) {
        this.messageHandler = messageHandler;
        this.repo = repo;
        this.emailCommunicator = emailCommunicator;
        this.clock = clock;
    }

    /** Connect to RabbitMQ (with retries, see the messaging library) and start receiving messages. */
    @Override
    public void start() {
        messageHandler.start(this);
        running = true;
    }

    @Override
    public void stop() {
        messageHandler.stop();
        running = false;
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public boolean handleMessage(String messageType, String message) {
        try {
            // Parse the body first (into a tree), then convert it to the event type. So invalid JSON is
            // reported for every message type, also unhandled ones.
            JsonNode messageObject = MessageSerializer.deserialize(message);
            switch (messageType) {
                case "CustomerRegistered" -> handle(toEvent(messageObject, CustomerRegistered.class));
                case "MaintenanceJobPlanned" -> handle(toEvent(messageObject, MaintenanceJobPlanned.class));
                case "MaintenanceJobFinished" -> handle(toEvent(messageObject, MaintenanceJobFinished.class));
                case "DayHasPassed" -> handle(toEvent(messageObject, DayHasPassed.class));
                default -> {
                    // Other message types are not relevant for this service; they are acked below.
                }
            }
        } catch (Exception ex) {
            // Known issue: every error is logged and the message is acked anyway (lost).
            log.error("Error while handling {} event.", messageType, ex);
        }

        return true;
    }

    private void handle(CustomerRegistered cr) {
        log.atInfo()
                .addKeyValue("Id", cr.customerId())
                .addKeyValue("Name", cr.name())
                .addKeyValue("Address", cr.address())
                .addKeyValue("PostalCode", cr.postalCode())
                .addKeyValue("City", cr.city())
                .log("Register customer: {}, {}, {}, {}, {}",
                        cr.customerId(), cr.name(), cr.address(), cr.postalCode(), cr.city());

        Customer customer = Customer.createFrom(cr);

        repo.registerCustomer(customer);
    }

    private void handle(MaintenanceJobPlanned mjp) {
        log.atInfo()
                .addKeyValue("Id", mjp.jobId())
                .addKeyValue("Description", mjp.description())
                .addKeyValue("CustomerId", mjp.customerInfo().id())
                .addKeyValue("VehicleLicenseNumber", mjp.vehicleInfo().licenseNumber())
                .log("Register Maintenance Job: {}, {}, {}, {}",
                        mjp.jobId(), mjp.description(), mjp.customerInfo().id(), mjp.vehicleInfo().licenseNumber());

        MaintenanceJob job = MaintenanceJob.createFrom(mjp);

        repo.registerMaintenanceJob(job);
    }

    private void handle(MaintenanceJobFinished mjf) {
        log.atInfo()
                .addKeyValue("Id", mjf.jobId())
                .addKeyValue("StartTime", mjf.startTime())
                .addKeyValue("EndTime", mjf.endTime())
                .log("Finish Maintenance Job: {}, {}, {}", mjf.jobId(), mjf.startTime(), mjf.endTime());

        repo.markMaintenanceJobAsFinished(mjf.jobId(), mjf.startTime(), mjf.endTime());
    }

    @SuppressWarnings("unused") // the event has no data; it is only the trigger
    private void handle(DayHasPassed dhp) {
        List<MaintenanceJob> jobs = repo.getMaintenanceJobsToBeInvoiced();
        // LinkedHashMap keeps the groups in order of first appearance.
        Map<String, List<MaintenanceJob>> jobsPerCustomerId = jobs.stream()
                .collect(Collectors.groupingBy(MaintenanceJob::customerId, LinkedHashMap::new, Collectors.toList()));
        for (Map.Entry<String, List<MaintenanceJob>> jobsPerCustomer : jobsPerCustomerId.entrySet()) {
            LocalDateTime invoiceDate = LocalDateTime.now(clock);
            String customerId = jobsPerCustomer.getKey();
            Customer customer = repo.getCustomer(customerId);

            // The invoice id is the invoice time plus the first (up to) 4 characters of the customer id.
            // An unknown customer gives null, and the NullPointerException on customer.customerId() ends the
            // handling of this message (caught and logged in handleMessage, a known issue): the remaining customers are
            // not invoiced.
            String invoiceId = createInvoiceId(invoiceDate, customerId);
            LocalDateTime invoiceDay = invoiceDate.toLocalDate().atStartOfDay();
            String invoiceCustomerId = customer.customerId();
            String jobIds = jobsPerCustomer.getValue().stream().map(MaintenanceJob::jobId)
                    .collect(Collectors.joining("|"));

            StringBuilder specification = new StringBuilder();
            BigDecimal totalAmount = BigDecimal.ZERO;
            for (MaintenanceJob job : jobsPerCustomer.getValue()) {
                double totalHours = totalHours(Duration.between(job.startTime(), job.endTime()));
                // The amount is the hours (as a decimal) times the rate, rounded to exactly 2 decimals (the
                // product has a scale of at least 2, because the rate has scale 2). Rounding is half to even
                // (banker's rounding), not HALF_UP: 3.25 h gives 60.125, which becomes 60.12.
                BigDecimal amount = toDecimal(totalHours).multiply(HOURLY_RATE).setScale(2, RoundingMode.HALF_EVEN);
                totalAmount = totalAmount.add(amount);
                appendLine(specification, job.endTime().format(DATE_FORMAT) + " : " + html(job.description())
                        + " on vehicle with license " + html(job.licenseNumber())
                        + " - Duration: " + formatDouble(totalHours) + " hour - Amount: &euro; " + amount.toPlainString());
            }
            Invoice invoice = new Invoice(invoiceId, invoiceDay, invoiceCustomerId, totalAmount,
                    specification.toString(), jobIds);

            // Known issue: the invoice is mailed first and stored afterwards (without a
            // transaction): when storing fails, the mail has gone out, the jobs stay un-invoiced, and the loop
            // ends here (the remaining customers are invoiced on the next DayHasPassed).
            sendInvoice(customer, invoice);
            repo.registerInvoice(invoice);

            log.atInfo()
                    .addKeyValue("Id", invoice.invoiceId())
                    .addKeyValue("Customer", customer.name())
                    .log("Invoice {} sent to {}", invoice.invoiceId(), customer.name());
        }
    }

    /** {@code yyyyMMddHHmmss-<first 4 characters of the customer id>}, or the whole id when it is shorter. */
    private static String createInvoiceId(LocalDateTime invoiceDate, String customerId) {
        String customerPart = customerId.substring(0, Math.min(INVOICE_ID_CUSTOMER_CHARS, customerId.length()));
        return invoiceDate.format(INVOICE_ID_FORMAT) + "-" + customerPart;
    }

    private void sendInvoice(Customer customer, Invoice invoice) {
        // Every inserted value is HTML-encoded: the customer data and the invoice id here, the job data when
        // the specification lines are built (they are stored as HTML too). The golden-file tests pin the
        // exact output.
        StringBuilder body = new StringBuilder();

        // top banner
        appendLine(body, "<html><body style='width: 1150px; font-family: Arial;'>");
        appendLine(body, "<img src='cid:banner.jpg' alt='Pitstop Garage'>");

        appendLine(body, "<table style='width: 100%; border: 0px; font-size: 25pt;'><tr>");
        appendLine(body, "<td>PITSTOP GARAGE</td>");
        appendLine(body, "<td style='text-align: right;'>INVOICE</td>");
        appendLine(body, "</tr></table>");

        appendLine(body, "<hr>");

        // invoice and customer details
        appendLine(body, "<table style='width: 100%; border: 0px;'><tr>");

        appendLine(body, "<td width='150px' valign='top'>");
        appendLine(body, "Invoice reference<br/>");
        appendLine(body, "Invoice date<br/>");
        appendLine(body, "Amount<br/>");
        appendLine(body, "Payment due by<br/>");
        appendLine(body, "</td>");

        appendLine(body, "<td valign='top'>");
        appendLine(body, ": " + html(invoice.invoiceId()) + "<br/>");
        appendLine(body, ": " + invoice.invoiceDate().format(DATE_FORMAT) + "<br/>");
        appendLine(body, ": &euro; " + invoice.amount().toPlainString() + "<br/>");
        appendLine(body, ": " + invoice.invoiceDate().plusDays(30).format(DATE_FORMAT) + "<br/>");
        appendLine(body, "</td>");

        appendLine(body, "<td width='50px' valign='top'>");
        appendLine(body, "To:");
        appendLine(body, "</td>");

        appendLine(body, "<td valign='top'>");
        appendLine(body, html(customer.name()) + "<br/>");
        appendLine(body, html(customer.address()) + "<br/>");
        appendLine(body, html(customer.postalCode()) + "<br/>");
        appendLine(body, html(customer.city()) + "<br/>");
        appendLine(body, "</td>");

        appendLine(body, "</tr></table>");

        appendLine(body, "<hr><br/>");

        // body
        appendLine(body, "Dear " + html(customer.name()) + ",<br/><br/>");
        appendLine(body, "Hereby we send you an invoice for maintenance we executed on your vehicle(s):<br/>");

        appendLine(body, "<ol>");
        for (String specificationLine : invoice.specification().split("\n")) {
            if (!specificationLine.isEmpty()) {
                appendLine(body, "<li>" + specificationLine + "</li>");
            }
        }
        appendLine(body, "</ol>");


        appendLine(body, "Total amount : &euro; " + invoice.amount().toPlainString() + "<br/><br/>");

        appendLine(body, "Payment terms : Payment within 30 days of invoice date.<br/><br/>");

        // payment details
        appendLine(body, "Payment details<br/><br/>");

        appendLine(body, "<table style='width: 100%; border: 0px;'><tr>");

        appendLine(body, "<td width='120px' valign='top'>");
        appendLine(body, "Bank<br/>");
        appendLine(body, "Name<br/>");
        appendLine(body, "IBAN<br/>");
        appendLine(body, "Reference<br/>");
        appendLine(body, "</td>");

        appendLine(body, "<td valign='top'>");
        appendLine(body, ": ING<br/>");
        appendLine(body, ": Pitstop Garage<br/>");
        appendLine(body, ": NL20INGB0001234567<br/>");
        appendLine(body, ": " + html(invoice.invoiceId()) + "<br/>");
        appendLine(body, "</td>");

        appendLine(body, "</tr></table><br/>");

        // greetings
        appendLine(body, "Greetings,<br/><br/>");
        appendLine(body, "The PitStop crew<br/>");

        appendLine(body, "</body></html>");

        // The banner is read here, so a missing banner fails in the worker, not in the communicator
        // (see Attachment).
        Attachment bannerImage = new Attachment("banner.jpg", readBanner(), "banner.jpg", true);

        MailMessage mailMessage = new MailMessage(
                "invoicing@pitstop.nl",
                "pitstop@prestoprint.nl",
                "Pitstop Garage Invoice #" + invoice.invoiceId(),
                body.toString(),
                true,
                List.of(bannerImage));

        emailCommunicator.sendEmail(mailMessage);
    }

    /**
     * The duration in hours, as a {@code double}: whole 100 ns ticks divided by the ticks per hour.
     */
    static double totalHours(Duration duration) {
        long ticks = duration.toNanos() / 100;
        return ticks / TICKS_PER_HOUR;
    }

    /**
     * Converts an hour count to a decimal: at most 15 significant digits (rounded half to
     * even), trailing zeros removed, never a negative scale. E.g. 3.25 → 3.25, 2.0 → 2,
     * 0.333... → 0.333333333333333. Exact decimals such as 0.05 (3 minutes) stay exact, so a tie like
     * 0.05 × 18.50 = 0.925 is rounded half to even (0.92).
     */
    static BigDecimal toDecimal(double value) {
        BigDecimal decimal = new BigDecimal(value).round(DOUBLE_TO_DECIMAL).stripTrailingZeros();
        return decimal.scale() < 0 ? decimal.setScale(0) : decimal;
    }

    /**
     * Formats an hour count: the shortest text that round-trips, without a trailing ".0" (2.0 → "2",
     * 3.25 → "3.25", 1/3 → "0.3333333333333333"), always in plain notation (no exponent).
     * {@code Double.toString} gives the shortest digits (JDK 19+).
     */
    static String formatDouble(double value) {
        return new BigDecimal(Double.toString(value)).stripTrailingZeros().toPlainString();
    }

    /** The value HTML-encoded; a missing value prints as an empty string (plain concatenation would print "null"). */
    private static String html(String value) {
        return HtmlEncoder.encode(value);
    }

    /**
     * Appends the text plus {@code \n}, also on Windows: the mail body must be the same on every platform
     * (the golden files in the tests pin it byte for byte).
     */
    private static void appendLine(StringBuilder builder, String text) {
        builder.append(text).append('\n');
    }

    private static byte[] readBanner() {
        try {
            return new ClassPathResource(BANNER_RESOURCE).getContentAsByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not read " + BANNER_RESOURCE + ".", ex);
        }
    }

    private static <T> T toEvent(JsonNode messageObject, Class<T> eventType) {
        return MessageSerializer.jsonMapper().treeToValue(messageObject, eventType);
    }
}
