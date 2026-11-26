package nl.pitstop.workshopmanagementeventhandler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

import nl.pitstop.infrastructure.messaging.MessageHandler;
import nl.pitstop.infrastructure.messaging.MessageSerializer;
import nl.pitstop.workshopmanagementeventhandler.dataaccess.CustomerRepository;
import nl.pitstop.workshopmanagementeventhandler.dataaccess.MaintenanceJobRepository;
import nl.pitstop.workshopmanagementeventhandler.dataaccess.VehicleRepository;
import nl.pitstop.workshopmanagementeventhandler.events.CustomerRegistered;
import nl.pitstop.workshopmanagementeventhandler.events.MaintenanceJobFinished;
import nl.pitstop.workshopmanagementeventhandler.events.MaintenanceJobPlanned;
import nl.pitstop.workshopmanagementeventhandler.events.MaintenanceJobPlanned.CustomerInfo;
import nl.pitstop.workshopmanagementeventhandler.events.MaintenanceJobPlanned.VehicleInfo;
import nl.pitstop.workshopmanagementeventhandler.events.VehicleRegistered;
import nl.pitstop.workshopmanagementeventhandler.model.Customer;
import nl.pitstop.workshopmanagementeventhandler.model.MaintenanceJob;
import nl.pitstop.workshopmanagementeventhandler.model.Vehicle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionOperations;

class EventHandlerWorkerTest {

    private static final LocalDateTime START_TIME = LocalDateTime.of(2026, 11, 26, 8, 0);
    private static final LocalDateTime END_TIME = LocalDateTime.of(2026, 11, 26, 11, 0);

    private MessageHandler messageHandler;
    private CustomerRepository customerRepository;
    private VehicleRepository vehicleRepository;
    private MaintenanceJobRepository maintenanceJobRepository;
    private CountingTransactionOperations transactionOperations;
    private EventHandlerWorker sut;

    @BeforeEach
    void setUp() {
        messageHandler = mock(MessageHandler.class);
        customerRepository = mock(CustomerRepository.class);
        vehicleRepository = mock(VehicleRepository.class);
        maintenanceJobRepository = mock(MaintenanceJobRepository.class);
        transactionOperations = new CountingTransactionOperations();
        sut = new EventHandlerWorker(messageHandler, customerRepository, vehicleRepository,
                maintenanceJobRepository, transactionOperations);
    }

    // ----- lifecycle -----

    @Test
    void start_StartsMessageHandlerWithWorkerAsCallback() {
        sut.start();

        verify(messageHandler).start(sut);
        assertThat(sut.isRunning()).isTrue();
    }

    @Test
    void stop_StopsMessageHandler() {
        sut.start();

        sut.stop();

        verify(messageHandler).stop();
        assertThat(sut.isRunning()).isFalse();
    }

    // ----- CustomerRegistered -----

    @Test
    void customerRegistered_InsertsCustomer_AndAcks() {
        var event = new CustomerRegistered(UUID.randomUUID(), "cust-1", "Jan Jansen", "+31612345678");

        boolean acked = handle(event);

        var customer = ArgumentCaptor.forClass(Customer.class);
        verify(customerRepository).saveAndFlush(customer.capture());
        assertThat(customer.getValue().getCustomerId()).isEqualTo("cust-1");
        assertThat(customer.getValue().getName()).isEqualTo("Jan Jansen");
        assertThat(customer.getValue().getTelephoneNumber()).isEqualTo("+31612345678");
        assertThat(customer.getValue().isNew()).as("save must INSERT, not merge").isTrue();
        assertThat(transactionOperations.transactions).isEqualTo(1);
        assertThat(acked).isTrue();
    }

    @Test
    void customerRegistered_DuplicateKey_IsSkipped_AndAcks() {
        when(customerRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate"));

        boolean acked = handle(new CustomerRegistered(UUID.randomUUID(), "cust-1", "Jan Jansen", "+31612345678"));

        assertThat(acked).isTrue();
    }

    // ----- VehicleRegistered -----

    @Test
    void vehicleRegistered_InsertsVehicle_AndAcks() {
        var event = new VehicleRegistered(UUID.randomUUID(), "AB-123-C", "Volkswagen", "Golf", "cust-1");

        boolean acked = handle(event);

        var vehicle = ArgumentCaptor.forClass(Vehicle.class);
        verify(vehicleRepository).saveAndFlush(vehicle.capture());
        assertThat(vehicle.getValue().getLicenseNumber()).isEqualTo("AB-123-C");
        assertThat(vehicle.getValue().getBrand()).isEqualTo("Volkswagen");
        assertThat(vehicle.getValue().getType()).isEqualTo("Golf");
        assertThat(vehicle.getValue().getOwnerId()).isEqualTo("cust-1");
        assertThat(transactionOperations.transactions).isEqualTo(1);
        assertThat(acked).isTrue();
    }

    @Test
    void vehicleRegistered_DuplicateKey_IsSkipped_AndAcks() {
        when(vehicleRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate"));

        boolean acked = handle(new VehicleRegistered(UUID.randomUUID(), "AB-123-C", "Volkswagen", "Golf", "cust-1"));

        assertThat(acked).isTrue();
    }

    // ----- MaintenanceJobPlanned -----

    @Test
    void maintenanceJobPlanned_KnownCustomerAndVehicle_InsertsOnlyJob_AndAcks() {
        var existingCustomer = new Customer("cust-1", "Jan Jansen", "+31612345678");
        var existingVehicle = new Vehicle("AB-123-C", "Volkswagen", "Golf", "cust-1");
        when(customerRepository.findById("cust-1")).thenReturn(Optional.of(existingCustomer));
        when(vehicleRepository.findById("AB-123-C")).thenReturn(Optional.of(existingVehicle));
        var event = maintenanceJobPlanned(UUID.randomUUID());

        boolean acked = handle(event);

        verify(customerRepository, never()).save(any());
        verify(vehicleRepository, never()).save(any());
        var job = ArgumentCaptor.forClass(MaintenanceJob.class);
        verify(maintenanceJobRepository).saveAndFlush(job.capture());
        assertThat(job.getValue().getId()).isEqualTo(event.jobId());
        assertThat(job.getValue().getStartTime()).isEqualTo(START_TIME);
        assertThat(job.getValue().getEndTime()).isEqualTo(END_TIME);
        assertThat(job.getValue().getDescription()).isEqualTo("Replace front brake pads");
        assertThat(job.getValue().getWorkshopPlanningDate()).isEqualTo(LocalDateTime.of(2026, 11, 26, 0, 0));
        assertThat(job.getValue().getCustomer()).isSameAs(existingCustomer);
        assertThat(job.getValue().getVehicle()).isSameAs(existingVehicle);
        assertThat(job.getValue().getActualStartTime()).isNull();
        assertThat(job.getValue().getActualEndTime()).isNull();
        assertThat(job.getValue().getNotes()).isNull();
        assertThat(transactionOperations.transactions).isEqualTo(1);
        assertThat(acked).isTrue();
    }

    @Test
    void maintenanceJobPlanned_UnknownCustomerAndVehicle_InsertsCustomerVehicleAndJob() {
        when(customerRepository.findById("cust-1")).thenReturn(Optional.empty());
        when(vehicleRepository.findById("AB-123-C")).thenReturn(Optional.empty());

        handle(maintenanceJobPlanned(UUID.randomUUID()));

        var customer = ArgumentCaptor.forClass(Customer.class);
        verify(customerRepository).save(customer.capture());
        assertThat(customer.getValue().getCustomerId()).isEqualTo("cust-1");
        assertThat(customer.getValue().getName()).isEqualTo("Jan Jansen");
        assertThat(customer.getValue().getTelephoneNumber()).isEqualTo("+31612345678");

        var vehicle = ArgumentCaptor.forClass(Vehicle.class);
        verify(vehicleRepository).save(vehicle.capture());
        assertThat(vehicle.getValue().getLicenseNumber()).isEqualTo("AB-123-C");
        assertThat(vehicle.getValue().getBrand()).isEqualTo("Volkswagen");
        assertThat(vehicle.getValue().getType()).isEqualTo("Golf");
        assertThat(vehicle.getValue().getOwnerId()).as("owner = the job's customer").isEqualTo("cust-1");

        var job = ArgumentCaptor.forClass(MaintenanceJob.class);
        verify(maintenanceJobRepository).saveAndFlush(job.capture());
        assertThat(job.getValue().getCustomer()).isSameAs(customer.getValue());
        assertThat(job.getValue().getVehicle()).isSameAs(vehicle.getValue());
        assertThat(transactionOperations.transactions).as("all inserts in one transaction").isEqualTo(1);
    }

    @Test
    void maintenanceJobPlanned_DuplicateKey_IsSkipped_AndAcks() {
        when(customerRepository.findById(any())).thenReturn(Optional.of(new Customer("cust-1", "Jan", "1")));
        when(vehicleRepository.findById(any())).thenReturn(Optional.of(new Vehicle("AB-123-C", "VW", "Golf", "1")));
        when(maintenanceJobRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("dup"));

        boolean acked = handle(maintenanceJobPlanned(UUID.randomUUID()));

        assertThat(acked).isTrue();
    }

    // ----- MaintenanceJobFinished -----

    @Test
    void maintenanceJobFinished_SetsActualTimesAndNotes_AndAcks() {
        var jobId = UUID.randomUUID();
        var job = new MaintenanceJob(jobId, START_TIME, END_TIME, null, null, START_TIME.toLocalDate().atStartOfDay(),
                "Replace front brake pads");
        when(maintenanceJobRepository.findById(jobId)).thenReturn(Optional.of(job));
        var actualStart = START_TIME.plusMinutes(15);
        var actualEnd = END_TIME.plusMinutes(30);

        boolean acked = handle(new MaintenanceJobFinished(UUID.randomUUID(), jobId, actualStart, actualEnd, "Done."));

        verify(maintenanceJobRepository).saveAndFlush(job);
        assertThat(job.getActualStartTime()).isEqualTo(actualStart);
        assertThat(job.getActualEndTime()).isEqualTo(actualEnd);
        assertThat(job.getNotes()).isEqualTo("Done.");
        assertThat(job.getStartTime()).as("planned times unchanged").isEqualTo(START_TIME);
        assertThat(job.getEndTime()).isEqualTo(END_TIME);
        assertThat(transactionOperations.transactions).isEqualTo(1);
        assertThat(acked).isTrue();
    }

    @Test
    void maintenanceJobFinished_UnknownJob_IsLoggedAndAcked() {
        // Known issue (Q14): a NullPointerException, caught by the catch-all, message acked.
        when(maintenanceJobRepository.findById(any())).thenReturn(Optional.empty());

        boolean acked = handle(new MaintenanceJobFinished(UUID.randomUUID(), UUID.randomUUID(), START_TIME, END_TIME,
                "Done."));

        verify(maintenanceJobRepository, never()).saveAndFlush(any());
        assertThat(acked).isTrue();
    }

    // ----- errors and other message types -----

    @Test
    void otherDatabaseError_IsLoggedAndAcked() {
        // Known issue (Q14): only duplicate keys are "skipped"; any other error escapes the handler,
        // is logged by the catch-all, and the message is acked (and lost).
        when(customerRepository.saveAndFlush(any())).thenThrow(new DataAccessResourceFailureException("db down"));

        boolean acked = handle(new CustomerRegistered(UUID.randomUUID(), "cust-1", "Jan Jansen", "+31612345678"));

        assertThat(acked).isTrue();
    }

    @Test
    void bodyThatDoesNotMatchTheMessageType_IsLoggedAndAcked() {
        // A startTime that is not a date fails the conversion to the record inside the try.
        boolean acked = sut.handleMessage("MaintenanceJobFinished",
                "{\"messageId\":\"" + UUID.randomUUID() + "\",\"startTime\":\"not a date\"}");

        assertThat(acked).isTrue();
        verifyNoInteractions(maintenanceJobRepository);
    }

    @Test
    void invalidJson_Throws_SoTheMessageIsNotAcked() {
        // The body is parsed before the try, so invalid JSON escapes handleMessage and the message handler
        // does not ack it.
        assertThatThrownBy(() -> sut.handleMessage("CustomerRegistered", "this is not json"))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void unknownMessageTypes_AreAckedWithoutTouchingTheDatabase() {
        String workshopPlanningCreated = "{\"messageId\":\"" + UUID.randomUUID()
                + "\",\"messageType\":\"WorkshopPlanningCreated\",\"date\":\"2026-11-26T00:00:00\"}";
        String dayHasPassed = "{\"messageId\":\"" + UUID.randomUUID() + "\",\"messageType\":\"DayHasPassed\"}";

        assertThat(sut.handleMessage("WorkshopPlanningCreated", workshopPlanningCreated)).isTrue();
        assertThat(sut.handleMessage("DayHasPassed", dayHasPassed)).isTrue();

        verifyNoInteractions(customerRepository, vehicleRepository, maintenanceJobRepository);
        assertThat(transactionOperations.transactions).isZero();
    }

    @Test
    void wireFormatSample_MaintenanceJobPlanned_IsMappedFromCamelCaseJson() {
        // The camelCase body as published by the WorkshopManagementAPI (contracts/samples).
        String body = """
                {
                  "messageId": "4a6b8c0d-5e7f-4a9b-9c3d-4e5f6a7b8c93",
                  "messageType": "MaintenanceJobPlanned",
                  "jobId": "0b6f1a5e-7c2d-4e8f-9a3b-5d4c6e7f8a9b",
                  "startTime": "2026-11-26T08:00:00",
                  "endTime": "2026-11-26T11:00:00",
                  "customerInfo": { "id": "cust-1", "name": "Jan Jansen", "telephoneNumber": "+31612345678" },
                  "vehicleInfo": { "licenseNumber": "AB-123-C", "brand": "Volkswagen", "type": "Golf" },
                  "description": "Replace front brake pads"
                }""";
        when(customerRepository.findById("cust-1")).thenReturn(Optional.empty());
        when(vehicleRepository.findById("AB-123-C")).thenReturn(Optional.empty());

        assertThat(sut.handleMessage("MaintenanceJobPlanned", body)).isTrue();

        var job = ArgumentCaptor.forClass(MaintenanceJob.class);
        verify(maintenanceJobRepository).saveAndFlush(job.capture());
        assertThat(job.getValue().getId()).isEqualTo(UUID.fromString("0b6f1a5e-7c2d-4e8f-9a3b-5d4c6e7f8a9b"));
        assertThat(job.getValue().getStartTime()).isEqualTo(START_TIME);
        assertThat(job.getValue().getCustomer().getName()).isEqualTo("Jan Jansen");
        assertThat(job.getValue().getVehicle().getBrand()).isEqualTo("Volkswagen");
    }

    // ----- helpers -----

    private boolean handle(Object event) {
        String messageType = event.getClass().getSimpleName();
        return sut.handleMessage(messageType, MessageSerializer.serialize(event));
    }

    private static MaintenanceJobPlanned maintenanceJobPlanned(UUID jobId) {
        return new MaintenanceJobPlanned(UUID.randomUUID(), jobId, START_TIME, END_TIME,
                new CustomerInfo("cust-1", "Jan Jansen", "+31612345678"),
                new VehicleInfo("AB-123-C", "Volkswagen", "Golf"),
                "Replace front brake pads");
    }

    /** Runs the callback directly (no real transaction) and counts the transactions that were started. */
    private static final class CountingTransactionOperations implements TransactionOperations {
        int transactions;

        @Override
        public <T> T execute(TransactionCallback<T> action) {
            transactions++;
            return action.doInTransaction(mock(TransactionStatus.class));
        }

        @Override
        public void executeWithoutResult(Consumer<TransactionStatus> action) {
            transactions++;
            action.accept(mock(TransactionStatus.class));
        }
    }
}
