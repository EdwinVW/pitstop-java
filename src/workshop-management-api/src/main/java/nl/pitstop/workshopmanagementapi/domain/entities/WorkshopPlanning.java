package nl.pitstop.workshopmanagementapi.domain.entities;

import static nl.pitstop.workshopmanagementapi.domain.businessrules.MaintenanceJobRules.finishedMaintenanceJobCanNotBeFinished;
import static nl.pitstop.workshopmanagementapi.domain.businessrules.MaintenanceJobRules.plannedMaintenanceJobShouldFallWithinOneBusinessDay;
import static nl.pitstop.workshopmanagementapi.domain.businessrules.WorkshopPlanningRules.numberOfParallelMaintenanceJobsMustNotExceedAvailableWorkStations;
import static nl.pitstop.workshopmanagementapi.domain.businessrules.WorkshopPlanningRules.numberOfParallelMaintenanceJobsOnAVehicleMustNotExceedOne;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import nl.pitstop.workshopmanagementapi.commands.FinishMaintenanceJob;
import nl.pitstop.workshopmanagementapi.commands.PlanMaintenanceJob;
import nl.pitstop.workshopmanagementapi.domain.core.AggregateRoot;
import nl.pitstop.workshopmanagementapi.domain.exceptions.BusinessRuleViolationException;
import nl.pitstop.workshopmanagementapi.domain.exceptions.InvalidValueException;
import nl.pitstop.workshopmanagementapi.domain.exceptions.MaintenanceJobNotFoundException;
import nl.pitstop.workshopmanagementapi.domain.valueobjects.LicenseNumber;
import nl.pitstop.workshopmanagementapi.domain.valueobjects.Timeslot;
import nl.pitstop.workshopmanagementapi.domain.valueobjects.WorkshopPlanningId;
import nl.pitstop.workshopmanagementapi.events.MaintenanceJobFinished;
import nl.pitstop.workshopmanagementapi.events.MaintenanceJobPlanned;
import nl.pitstop.workshopmanagementapi.events.WorkshopPlanningCreated;
import nl.pitstop.workshopmanagementapi.events.WorkshopPlanningEvent;

/**
 * The planning of the workshop for one day: the event-sourced aggregate root of the WorkshopManagementAPI.
 * Its id is the date ({@code yyyy-MM-dd}).
 *
 * <p>Typical use (by the command handlers):
 * <ul>
 *   <li>new day: {@link #create(LocalDate)} (raises {@link WorkshopPlanningCreated});</li>
 *   <li>existing day: {@link #WorkshopPlanning(LocalDate, List)} with the events from the event store;</li>
 *   <li>then {@link #planMaintenanceJob} or {@link #finishMaintenanceJob}, and store/publish
 *       {@link #getEvents()} with {@link #getOriginalVersion()} as the expected version.</li>
 * </ul>
 */
public class WorkshopPlanning extends AggregateRoot<WorkshopPlanningId, WorkshopPlanningEvent> {

    /**
     * The maintenance jobs of this day. Deliberately without an initializer: it is set by applying
     * {@link WorkshopPlanningCreated}, so it is {@code null} for a planning without events.
     */
    private List<MaintenanceJob> jobs;

    /** Creates an empty planning (version 0, no events, {@code getJobs()} is {@code null}). */
    public WorkshopPlanning(LocalDate date) {
        super(WorkshopPlanningId.create(date));
    }

    /**
     * Restores a planning from its events (from the event store).
     *
     * @param date   the date of the planning
     * @param events the events of the planning, in version order
     */
    public WorkshopPlanning(LocalDate date, List<? extends WorkshopPlanningEvent> events) {
        super(WorkshopPlanningId.create(date));
        replayEvents(events);
    }

    /**
     * Creates a new planning for the specified date, and raises {@link WorkshopPlanningCreated}
     * (with the date at midnight, a new message id; version 1).
     *
     * @param date the date to create the planning for
     */
    public static WorkshopPlanning create(LocalDate date) {
        WorkshopPlanning planning = new WorkshopPlanning(date);
        WorkshopPlanningCreated e = new WorkshopPlanningCreated(UUID.randomUUID(), date.atStartOfDay());
        planning.raiseEvent(e);
        return planning;
    }

    /**
     * Plans a maintenance job, and raises {@link MaintenanceJobPlanned}.
     *
     * @throws BusinessRuleViolationException when a business rule is violated: the job is not within one day,
     *                                        overlaps with 3 other jobs, or overlaps with another job of the vehicle
     * @throws InvalidValueException          when the start-time is not before the end-time, or the license number
     *                                        is invalid
     */
    public void planMaintenanceJob(PlanMaintenanceJob command) {
        // check business rules
        plannedMaintenanceJobShouldFallWithinOneBusinessDay(command);
        numberOfParallelMaintenanceJobsMustNotExceedAvailableWorkStations(this, command);
        numberOfParallelMaintenanceJobsOnAVehicleMustNotExceedOne(this, command);

        // handle event
        MaintenanceJobPlanned e = MaintenanceJobPlanned.createFrom(command);
        raiseEvent(e);
    }

    /**
     * Finishes a planned maintenance job, and raises {@link MaintenanceJobFinished}.
     *
     * @throws MaintenanceJobNotFoundException when the planning has no job with the command's job id
     * @throws BusinessRuleViolationException  when the job is already finished
     * @throws InvalidValueException           when the start-time is not before the end-time
     */
    public void finishMaintenanceJob(FinishMaintenanceJob command) {
        // find job
        MaintenanceJob job = findJob(command.jobId());
        if (job == null) {
            // Known issue (Q2): the message misses "not", and the API turns this exception into a 500.
            throw new MaintenanceJobNotFoundException(
                    "Maintenance job with id %s found.".formatted(command.jobId()));
        }

        // check business rules
        finishedMaintenanceJobCanNotBeFinished(job);

        // handle event
        MaintenanceJobFinished e = MaintenanceJobFinished.createFrom(command);
        raiseEvent(e);
    }

    /**
     * The maintenance jobs of this day, in the order they were planned (a read-only view); {@code null} for a
     * planning without events.
     */
    public List<MaintenanceJob> getJobs() {
        return (jobs == null) ? null : Collections.unmodifiableList(jobs);
    }

    /**
     * Applies an event to the state. Caution: this is also called while replaying events to restore state,
     * so do not execute any checks that could fail, nor introduce side effects.
     */
    @Override
    protected void when(WorkshopPlanningEvent event) {
        // Exhaustive over the sealed interface: adding an event type without a case is a compile error.
        switch (event) {
            case WorkshopPlanningCreated e -> handle(e);
            case MaintenanceJobPlanned e -> handle(e);
            case MaintenanceJobFinished e -> handle(e);
        }
    }

    private void handle(WorkshopPlanningCreated e) {
        jobs = new ArrayList<>();
    }

    private void handle(MaintenanceJobPlanned e) {
        MaintenanceJob job = new MaintenanceJob(e.jobId());
        Customer customer = new Customer(e.customerInfo().id(), e.customerInfo().name(),
                e.customerInfo().telephoneNumber());
        LicenseNumber licenseNumber = LicenseNumber.create(e.vehicleInfo().licenseNumber());
        Vehicle vehicle = new Vehicle(licenseNumber, e.vehicleInfo().brand(), e.vehicleInfo().type(), customer.getId());
        Timeslot plannedTimeslot = Timeslot.create(e.startTime(), e.endTime());
        job.plan(plannedTimeslot, vehicle, customer, e.description());
        jobs.add(job);
    }

    private void handle(MaintenanceJobFinished e) {
        // Unknown job: NullPointerException. Cannot happen for raised events,
        // because finishMaintenanceJob checks the job first.
        MaintenanceJob job = findJob(e.jobId());
        Timeslot actualTimeslot = Timeslot.create(e.startTime(), e.endTime());
        job.finish(actualTimeslot, e.notes());
    }

    private MaintenanceJob findJob(UUID jobId) {
        return jobs.stream()
                .filter(j -> j.getId().equals(jobId))
                .findFirst()
                .orElse(null);
    }
}
