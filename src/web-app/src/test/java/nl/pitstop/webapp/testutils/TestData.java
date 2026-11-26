package nl.pitstop.webapp.testutils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import nl.pitstop.webapp.models.Customer;
import nl.pitstop.webapp.models.MaintenanceJob;
import nl.pitstop.webapp.models.Vehicle;
import nl.pitstop.webapp.models.WorkshopPlanning;

/** Test data that matches the demo data of the running stack (contracts/samples). */
public final class TestData {

    public static final String CUSTOMER_ID = "3f8a1c2e9b7d4e6fa0c5d3b2e1f4a6c7";
    public static final String LICENSE_NUMBER = "AB-123-C";
    public static final UUID PLANNED_JOB_ID = UUID.fromString("85ead850-10e2-4db7-9803-160c7b6b1911");
    public static final UUID COMPLETED_JOB_ID = UUID.fromString("262fe127-6c45-463a-842c-790f52d9f3b6");

    private TestData() {
    }

    public static Customer customer() {
        Customer customer = new Customer();
        customer.setCustomerId(CUSTOMER_ID);
        customer.setName("Jan Jansen");
        customer.setAddress("Hoofdstraat 1");
        customer.setPostalCode("1234 AB");
        customer.setCity("Amsterdam");
        customer.setTelephoneNumber("+31612345678");
        customer.setEmailAddress("jan.jansen@example.com");
        return customer;
    }

    public static Vehicle vehicle() {
        Vehicle vehicle = new Vehicle();
        vehicle.setLicenseNumber(LICENSE_NUMBER);
        vehicle.setBrand("Volkswagen");
        vehicle.setType("Golf");
        vehicle.setOwnerId(CUSTOMER_ID);
        return vehicle;
    }

    public static MaintenanceJob plannedJob(LocalDate date) {
        MaintenanceJob job = new MaintenanceJob();
        job.setId(PLANNED_JOB_ID);
        job.setStartTime(date.atTime(13, 0));
        job.setEndTime(date.atTime(15, 0));
        Vehicle vehicle = vehicle();
        vehicle.setOwnerId(null); // known issue Q4: the WorkshopManagementAPI never fills it
        job.setVehicle(vehicle);
        job.setCustomer(customer());
        job.setDescription("Replace front brake pads");
        return job;
    }

    public static MaintenanceJob completedJob(LocalDate date) {
        MaintenanceJob job = plannedJob(date);
        job.setId(COMPLETED_JOB_ID);
        job.setStartTime(date.atTime(8, 0));
        job.setEndTime(date.atTime(11, 0));
        job.setActualStartTime(date.atTime(8, 15));
        job.setActualEndTime(date.atTime(11, 30));
        job.setNotes("Front brake pads replaced.");
        return job;
    }

    public static WorkshopPlanning planning(LocalDate date, MaintenanceJob... jobs) {
        WorkshopPlanning planning = new WorkshopPlanning();
        planning.setDate(date.atStartOfDay());
        planning.setJobs(List.of(jobs));
        return planning;
    }

    public static LocalDateTime at(LocalDate date, int hour, int minute) {
        return date.atTime(hour, minute);
    }
}
