package nl.pitstop.notificationservice;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import nl.pitstop.infrastructure.messaging.MessageHandler;
import nl.pitstop.infrastructure.messaging.MessageHandlerCallback;
import nl.pitstop.infrastructure.messaging.MessageSerializer;
import nl.pitstop.notificationservice.events.CustomerRegistered;
import nl.pitstop.notificationservice.events.DayHasPassed;
import nl.pitstop.notificationservice.events.MaintenanceJobFinished;
import nl.pitstop.notificationservice.events.MaintenanceJobPlanned;
import nl.pitstop.notificationservice.model.Customer;
import nl.pitstop.notificationservice.model.MaintenanceJob;
import nl.pitstop.notificationservice.notificationchannels.EmailNotifier;
import nl.pitstop.notificationservice.repositories.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * Keeps track of customers and their planned jobs, and on {@code DayHasPassed} sends every customer with a
 * job today one reminder mail.
 *
 * <p>A {@link SmartLifecycle} bean and the {@code MessageHandlerCallback}: Spring calls {@link #start()} after
 * all beans are created (so after the repository has initialized the database), and {@link #stop()} on
 * shutdown.
 */
@Component
public class NotificationWorker implements SmartLifecycle, MessageHandlerCallback {

    private static final Logger log = LoggerFactory.getLogger(NotificationWorker.class);

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    private final MessageHandler messageHandler;
    private final NotificationRepository repo;
    private final EmailNotifier emailNotifier;
    private final Clock clock;
    private volatile boolean running;

    public NotificationWorker(MessageHandler messageHandler, NotificationRepository repo,
            EmailNotifier emailNotifier, Clock clock) {
        this.messageHandler = messageHandler;
        this.repo = repo;
        this.emailNotifier = emailNotifier;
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
        Customer customer = Customer.createFrom(cr);

        log.atInfo()
                .addKeyValue("Id", customer.customerId())
                .addKeyValue("Name", customer.name())
                .addKeyValue("TelephoneNumber", customer.telephoneNumber())
                .addKeyValue("Email", customer.emailAddress())
                .log("Register customer: {}, {}, {}, {}",
                        customer.customerId(), customer.name(), customer.telephoneNumber(),
                        customer.emailAddress());

        repo.registerCustomer(customer);
    }

    private void handle(MaintenanceJobPlanned mjp) {
        MaintenanceJob job = MaintenanceJob.createFrom(mjp);

        log.atInfo()
                .addKeyValue("Id", job.jobId())
                .addKeyValue("CustomerId", job.customerId())
                .addKeyValue("VehicleLicenseNumber", job.licenseNumber())
                .addKeyValue("StartTime", job.startTime())
                .addKeyValue("Description", job.description())
                .log("Register Maintenance Job: {}, {}, {}, {}, {}",
                        job.jobId(), job.customerId(), job.licenseNumber(), job.startTime(), job.description());

        repo.registerMaintenanceJob(job);
    }

    private void handle(MaintenanceJobFinished mjf) {
        log.atInfo()
                .addKeyValue("Id", mjf.jobId())
                .log("Remove finished Maintenance Job: {}", mjf.jobId());

        repo.removeMaintenanceJobs(List.of(mjf.jobId()));
    }

    @SuppressWarnings("unused") // the event has no data; it is only the trigger
    private void handle(DayHasPassed dhp) {
        LocalDateTime today = LocalDateTime.now(clock);

        List<MaintenanceJob> jobsToNotify = repo.getMaintenanceJobsForToday(today);
        // LinkedHashMap keeps the groups in order of first appearance.
        Map<String, List<MaintenanceJob>> jobsPerCustomerId = jobsToNotify.stream()
                .collect(Collectors.groupingBy(MaintenanceJob::customerId, LinkedHashMap::new, Collectors.toList()));
        for (Map.Entry<String, List<MaintenanceJob>> jobsPerCustomer : jobsPerCustomerId.entrySet()) {
            // build notification body
            String customerId = jobsPerCustomer.getKey();
            // Known issue: an unknown customer gives null, and the NullPointerException below ends the
            // handling of this message (caught and logged in handleMessage, a known issue).
            Customer customer = repo.getCustomer(customerId);
            StringBuilder body = new StringBuilder();
            appendLine(body, "Dear " + customer.name() + ",\n");
            appendLine(body, "We would like to remind you that you have an appointment with us for maintenance on your vehicle(s):\n");
            for (MaintenanceJob job : jobsPerCustomer.getValue()) {
                appendLine(body, "- " + job.startTime().format(DATE_FORMAT) + " at " + job.startTime().format(TIME_FORMAT) + " : " +
                        job.description() + " on vehicle with license-number " + job.licenseNumber());
            }

            appendLine(body, "\nPlease make sure you're present at least 10 minutes before the (first) job is planned.");
            appendLine(body, "Once arrived, you can notify your arrival at our front-desk.\n");
            appendLine(body, "Greetings,\n");
            appendLine(body, "The PitStop crew");

            log.atInfo()
                    .addKeyValue("CustomerName", customer.name())
                    .log("Sent notification to: {}", customer.name());

            // send notification
            emailNotifier.sendEmail(
                    customer.emailAddress(), "noreply@pitstop.nl", "Vehicle maintenance reminder", body.toString());

            // remove jobs for which a notification was sent
            repo.removeMaintenanceJobs(jobsPerCustomer.getValue().stream().map(MaintenanceJob::jobId).toList());
        }
    }

    /**
     * Appends the text plus the platform line separator. The texts themselves contain literal {@code \n}s;
     * the service runs on Linux in Docker, so both are {@code \n} there.
     */
    private static void appendLine(StringBuilder builder, String text) {
        builder.append(text).append(System.lineSeparator());
    }

    private static <T> T toEvent(JsonNode messageObject, Class<T> eventType) {
        return MessageSerializer.jsonMapper().treeToValue(messageObject, eventType);
    }
}
