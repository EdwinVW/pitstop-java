package nl.pitstop.workshopmanagementeventhandler;

import nl.pitstop.infrastructure.messaging.MessageHandler;
import nl.pitstop.infrastructure.messaging.MessageHandlerCallback;
import nl.pitstop.infrastructure.messaging.MessageSerializer;
import nl.pitstop.workshopmanagementeventhandler.dataaccess.CustomerRepository;
import nl.pitstop.workshopmanagementeventhandler.dataaccess.MaintenanceJobRepository;
import nl.pitstop.workshopmanagementeventhandler.dataaccess.VehicleRepository;
import nl.pitstop.workshopmanagementeventhandler.events.CustomerRegistered;
import nl.pitstop.workshopmanagementeventhandler.events.MaintenanceJobFinished;
import nl.pitstop.workshopmanagementeventhandler.events.MaintenanceJobPlanned;
import nl.pitstop.workshopmanagementeventhandler.events.VehicleRegistered;
import nl.pitstop.workshopmanagementeventhandler.model.Customer;
import nl.pitstop.workshopmanagementeventhandler.model.MaintenanceJob;
import nl.pitstop.workshopmanagementeventhandler.model.Vehicle;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionOperations;
import tools.jackson.databind.JsonNode;

/**
 * Keeps the WorkshopManagement read model up to date: it consumes the customer, vehicle and
 * maintenance-job events from the {@code WorkshopManagement} queue and stores them in the
 * WorkshopManagement database, which the WorkshopManagementAPI reads as reference data.
 *
 * <p>A {@link SmartLifecycle} bean: {@link #start()} starts the message handler with this worker as callback,
 * {@link #stop()} stops it.
 *
 * <p>The worker is a Spring singleton, and every message is handled in its own transaction, with its own
 * persistence context. A failed message therefore never affects the next one.
 */
@Component
public class EventHandlerWorker implements SmartLifecycle, MessageHandlerCallback {

    private static final Logger log = LoggerFactory.getLogger(EventHandlerWorker.class);

    private final MessageHandler messageHandler;
    private final CustomerRepository customerRepository;
    private final VehicleRepository vehicleRepository;
    private final MaintenanceJobRepository maintenanceJobRepository;
    private final TransactionOperations transactionOperations;
    private volatile boolean running;

    public EventHandlerWorker(MessageHandler messageHandler, CustomerRepository customerRepository,
            VehicleRepository vehicleRepository, MaintenanceJobRepository maintenanceJobRepository,
            TransactionOperations transactionOperations) {
        this.messageHandler = messageHandler;
        this.customerRepository = customerRepository;
        this.vehicleRepository = vehicleRepository;
        this.maintenanceJobRepository = maintenanceJobRepository;
        this.transactionOperations = transactionOperations;
    }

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
    public boolean handleMessage(String messageType, String body) {
        // The body is parsed outside the try. Invalid JSON throws, so the
        // message handler logs it and the message is not acknowledged.
        JsonNode messageObject = MessageSerializer.deserialize(body);
        try {
            switch (messageType) {
                case "CustomerRegistered" -> handle(toEvent(messageObject, CustomerRegistered.class));
                case "VehicleRegistered" -> handle(toEvent(messageObject, VehicleRegistered.class));
                case "MaintenanceJobPlanned" -> handle(toEvent(messageObject, MaintenanceJobPlanned.class));
                case "MaintenanceJobFinished" -> handle(toEvent(messageObject, MaintenanceJobFinished.class));
                default -> {
                    // Other message types on the exchange (WorkshopPlanningCreated, DayHasPassed, ...)
                    // are of no interest to this service; they are acknowledged below.
                }
            }
        } catch (Exception ex) {
            JsonNode messageIdNode = messageObject.get("messageId");
            String messageId = messageIdNode != null ? messageIdNode.asString() : "[unknown]";
            log.atError()
                    .setCause(ex)
                    .addKeyValue("MessageType", messageType)
                    .addKeyValue("MessageId", messageId)
                    .log("Error while handling {} message with id {}.", messageType, messageId);
        }

        // Known issue (Q14): "Always acknowledge message - any errors need to be dealt with
        // locally", so a message that failed is lost.
        return true;
    }

    // Each handler runs its database work in one transaction and ends with saveAndFlush: the flush runs
    // the SQL inside the try, so a duplicate key surfaces there as a DataIntegrityViolationException,
    // instead of as a commit failure.

    private void handle(VehicleRegistered e) {
        log.atInfo()
                .addKeyValue("LicenseNumber", e.licenseNumber())
                .addKeyValue("Brand", e.brand())
                .addKeyValue("Type", e.type())
                .addKeyValue("OwnerId", e.ownerId())
                .log("Register Vehicle: {}, {}, {}, Owner Id: {}",
                        e.licenseNumber(), e.brand(), e.type(), e.ownerId());

        try {
            transactionOperations.executeWithoutResult(status ->
                    vehicleRepository.saveAndFlush(Vehicle.createFrom(e)));
        } catch (DataIntegrityViolationException ex) {
            // Logged as a warning, like the other "Skipped" lines.
            log.warn("Skipped adding vehicle with license number {}.", e.licenseNumber());
        }
    }

    private void handle(CustomerRegistered e) {
        log.atInfo()
                .addKeyValue("CustomerId", e.customerId())
                .addKeyValue("Name", e.name())
                .addKeyValue("TelephoneNumber", e.telephoneNumber())
                .log("Register Customer: {}, {}, {}", e.customerId(), e.name(), e.telephoneNumber());

        try {
            transactionOperations.executeWithoutResult(status ->
                    customerRepository.saveAndFlush(Customer.createFrom(e)));
        } catch (DataIntegrityViolationException ex) {
            log.atWarn()
                    .addKeyValue("CustomerId", e.customerId())
                    .log("Skipped adding customer with customer id {}.", e.customerId());
        }
    }

    private void handle(MaintenanceJobPlanned e) {
        log.atInfo()
                .addKeyValue("JobId", e.jobId())
                .addKeyValue("StartTime", e.startTime())
                .addKeyValue("EndTime", e.endTime())
                .addKeyValue("CustomerName", e.customerInfo().name())
                .addKeyValue("LicenseNumber", e.vehicleInfo().licenseNumber())
                .log("Register Maintenance Job: {}, {}, {}, {}, {}", e.jobId(), e.startTime(), e.endTime(),
                        e.customerInfo().name(), e.vehicleInfo().licenseNumber());

        try {
            transactionOperations.executeWithoutResult(status -> {
                // determine customer
                Customer customer = customerRepository.findById(e.customerInfo().id()).orElse(null);
                if (customer == null) {
                    // A new customer needs an explicit save (an INSERT at the flush, before the job's INSERT).
                    customer = Customer.createFrom(e.customerInfo());
                    customerRepository.save(customer);
                }

                // determine vehicle
                Vehicle vehicle = vehicleRepository.findById(e.vehicleInfo().licenseNumber()).orElse(null);
                if (vehicle == null) {
                    vehicle = Vehicle.createFrom(e.vehicleInfo(), customer.getCustomerId());
                    vehicleRepository.save(vehicle);
                }

                // insert maintenance job
                maintenanceJobRepository.saveAndFlush(MaintenanceJob.createFrom(e, customer, vehicle));
            });
        } catch (DataIntegrityViolationException ex) {
            log.atWarn()
                    .addKeyValue("JobId", e.jobId())
                    .log("Skipped adding maintenance job with id {}.", e.jobId());
        }
    }

    private void handle(MaintenanceJobFinished e) {
        // Known issue: the property names are ActualStartTime and EndTime (not ActualEndTime).
        log.atInfo()
                .addKeyValue("JobId", e.jobId())
                .addKeyValue("ActualStartTime", e.startTime())
                .addKeyValue("EndTime", e.endTime())
                .log("Finish Maintenance job: {}, {}, {}", e.jobId(), e.startTime(), e.endTime());

        try {
            transactionOperations.executeWithoutResult(status -> {
                MaintenanceJob job = maintenanceJobRepository.findById(e.jobId()).orElse(null);
                // Known issue (Q14): there is no null check: an unknown job throws a
                // NullPointerException, which handleMessage logs as an
                // error, and the message is acknowledged anyway.
                job.setActualStartTime(e.startTime());
                job.setActualEndTime(e.endTime());
                job.setNotes(e.notes());
                // Not strictly needed (the loaded job is managed, so the change is flushed at commit),
                // but explicit, like EF's SaveChangesAsync, and the flush keeps errors inside the try.
                maintenanceJobRepository.saveAndFlush(job);
            });
        } catch (DataIntegrityViolationException ex) {
            // Known issue: the message says "adding", although this handler updates the job.
            log.atWarn()
                    .addKeyValue("JobId", e.jobId())
                    .log("Skipped adding maintenance job with id {}.", e.jobId());
        }
    }

    private static <T> T toEvent(JsonNode messageObject, Class<T> eventType) {
        return MessageSerializer.jsonMapper().treeToValue(messageObject, eventType);
    }
}
