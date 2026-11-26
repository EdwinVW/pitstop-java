package nl.pitstop.webapp.models;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * A maintenance job as returned by the WorkshopManagementAPI (inside a planning, or on its own).
 */
public class MaintenanceJob {

    private UUID id;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Vehicle vehicle;
    private Customer customer;
    private String description;
    private LocalDateTime actualStartTime;
    private LocalDateTime actualEndTime;
    private String notes;
    private LocalDateTime workshopPlanningDate;

    /**
     * Derived from the actual end time; the {@code status} property in the API's JSON is ignored
     * (there is no setter, and unknown JSON properties are ignored).
     */
    public String getStatus() {
        return actualEndTime != null ? "Completed" : "Planned";
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public void setEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public void setVehicle(Vehicle vehicle) {
        this.vehicle = vehicle;
    }

    public Customer getCustomer() {
        return customer;
    }

    public void setCustomer(Customer customer) {
        this.customer = customer;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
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

    public void setWorkshopPlanningDate(LocalDateTime workshopPlanningDate) {
        this.workshopPlanningDate = workshopPlanningDate;
    }
}
