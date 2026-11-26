package nl.pitstop.workshopmanagementapi.domain.entities;

import java.util.UUID;

import nl.pitstop.workshopmanagementapi.domain.core.Entity;
import nl.pitstop.workshopmanagementapi.domain.valueobjects.Timeslot;

/**
 * A maintenance job on a vehicle, part of a {@link WorkshopPlanning}. A job is first planned (planned
 * timeslot, vehicle, customer, description) and later finished (actual timeslot, notes).
 *
 * <p>Only the aggregate changes a job (while applying its events); the job itself checks no rules.
 */
public class MaintenanceJob extends Entity<UUID> {

    private Timeslot plannedTimeslot;
    private Vehicle vehicle;
    private Customer customer;
    private String description;
    private Timeslot actualTimeslot;
    private String notes;

    public MaintenanceJob(UUID id) {
        super(id);
    }

    public void plan(Timeslot timeslot, Vehicle vehicle, Customer customer, String description) {
        this.plannedTimeslot = timeslot;
        this.vehicle = vehicle;
        this.customer = customer;
        this.description = description;
    }

    public void finish(Timeslot actualTimeslot, String notes) {
        this.actualTimeslot = actualTimeslot;
        this.notes = notes;
    }

    public Timeslot getPlannedTimeslot() {
        return plannedTimeslot;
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

    /** The actual timeslot; {@code null} until the job is finished. */
    public Timeslot getActualTimeslot() {
        return actualTimeslot;
    }

    /** The mechanic's notes; {@code null} until the job is finished. */
    public String getNotes() {
        return notes;
    }

    /** {@code "Planned"} or {@code "Completed"} (a string, derived from the actual timeslot). */
    public String getStatus() {
        return (actualTimeslot == null) ? "Planned" : "Completed";
    }
}
