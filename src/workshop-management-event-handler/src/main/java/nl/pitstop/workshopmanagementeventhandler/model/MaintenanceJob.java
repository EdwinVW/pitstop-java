package nl.pitstop.workshopmanagementeventhandler.model;

import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import nl.pitstop.workshopmanagementeventhandler.events.MaintenanceJobPlanned;

/** A maintenance job in the WorkshopManagement read model (table {@code MaintenanceJob}). */
@Entity
@Table(name = "MaintenanceJob")
public class MaintenanceJob extends AssignedIdEntity<UUID> {

    @Id
    @Column(name = "Id")
    private UUID id;

    @Column(name = "StartTime")
    private LocalDateTime startTime;

    @Column(name = "EndTime")
    private LocalDateTime endTime;

    // Lazy: the worker never needs the customer or vehicle of a loaded job.
    // The column names follow the pattern <navigation><principal key>.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "VehicleLicenseNumber")
    private Vehicle vehicle;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "CustomerId")
    private Customer customer;

    @Column(name = "Description")
    private String description;

    @Column(name = "ActualStartTime")
    private LocalDateTime actualStartTime;

    @Column(name = "ActualEndTime")
    private LocalDateTime actualEndTime;

    @Column(name = "Notes")
    private String notes;

    // The date of StartTime at midnight, stored as a datetime2: a LocalDateTime, not a LocalDate.
    @Column(name = "WorkshopPlanningDate")
    private LocalDateTime workshopPlanningDate;

    /** For JPA. */
    protected MaintenanceJob() {
    }

    public MaintenanceJob(UUID id, LocalDateTime startTime, LocalDateTime endTime, Customer customer,
            Vehicle vehicle, LocalDateTime workshopPlanningDate, String description) {
        this.id = id;
        this.startTime = startTime;
        this.endTime = endTime;
        this.customer = customer;
        this.vehicle = vehicle;
        this.workshopPlanningDate = workshopPlanningDate;
        this.description = description;
    }

    /** The planned job; the workshop planning date is the date part (midnight) of the start time. */
    public static MaintenanceJob createFrom(MaintenanceJobPlanned event, Customer customer, Vehicle vehicle) {
        return new MaintenanceJob(event.jobId(), event.startTime(), event.endTime(), customer, vehicle,
                event.startTime().toLocalDate().atStartOfDay(), event.description());
    }

    @Override
    public UUID getId() {
        return id;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public Customer getCustomer() {
        return customer;
    }

    public String getDescription() {
        return description;
    }

    public LocalDateTime getActualStartTime() {
        return actualStartTime;
    }

    public void setActualStartTime(LocalDateTime actualStartTime) {
        this.actualStartTime = actualStartTime;
    }

    public LocalDateTime getActualEndTime() {
        return actualEndTime;
    }

    public void setActualEndTime(LocalDateTime actualEndTime) {
        this.actualEndTime = actualEndTime;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public LocalDateTime getWorkshopPlanningDate() {
        return workshopPlanningDate;
    }
}
