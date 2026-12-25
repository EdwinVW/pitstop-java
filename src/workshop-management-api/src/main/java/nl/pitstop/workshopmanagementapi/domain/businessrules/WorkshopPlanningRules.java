package nl.pitstop.workshopmanagementapi.domain.businessrules;

import nl.pitstop.workshopmanagementapi.commands.PlanMaintenanceJob;
import nl.pitstop.workshopmanagementapi.domain.entities.WorkshopPlanning;
import nl.pitstop.workshopmanagementapi.domain.exceptions.BusinessRuleViolationException;
import nl.pitstop.workshopmanagementapi.domain.valueobjects.LicenseNumber;

/**
 * The business rules for planning a job in a workshop planning: static methods that take the planning as their
 * first parameter.
 */
public final class WorkshopPlanningRules {

    /** The maximum number of parallel jobs in the workshop (restricted by the available workstations). */
    private static final int AVAILABLE_WORKSTATIONS = 3;

    private WorkshopPlanningRules() {
    }

    /**
     * A new job may not overlap with {@value #AVAILABLE_WORKSTATIONS} or more planned jobs. All jobs of the day
     * count (finished ones too), by their planned timeslot.
     *
     * @throws BusinessRuleViolationException when the job would be the 4th parallel job
     */
    public static void numberOfParallelMaintenanceJobsMustNotExceedAvailableWorkStations(
            WorkshopPlanning planning, PlanMaintenanceJob command) {
        long overlappingJobs = planning.getJobs().stream()
                .filter(j -> j.getPlannedTimeslot().overlapsWith(command.startTime(), command.endTime()))
                .count();
        if (overlappingJobs >= AVAILABLE_WORKSTATIONS) {
            // The message says "more than 3", while the rule already fires at 3 overlapping jobs (known issue).
            throw new BusinessRuleViolationException(
                    "Maintenancejob overlaps with more than %d other jobs.".formatted(AVAILABLE_WORKSTATIONS));
        }
    }

    /**
     * A vehicle can have only 1 job at a time.
     *
     * @throws BusinessRuleViolationException when a job for the same vehicle overlaps with the new job
     */
    public static void numberOfParallelMaintenanceJobsOnAVehicleMustNotExceedOne(
            WorkshopPlanning planning, PlanMaintenanceJob command) {
        // Both sides are LicenseNumber values (upper case), so "ab-12-cd" is the same vehicle as "AB-12-CD".
        // An invalid license number throws an InvalidValueException here.
        LicenseNumber licenseNumber = LicenseNumber.create(command.vehicleInfo().licenseNumber());
        boolean vehicleIsBusy = planning.getJobs().stream()
                .anyMatch(j -> j.getVehicle().getId().equals(licenseNumber)
                        && j.getPlannedTimeslot().overlapsWith(command.startTime(), command.endTime()));
        if (vehicleIsBusy) {
            throw new BusinessRuleViolationException(
                    "Only 1 maintenance job can be executed on a vehicle during a certain time-slot.");
        }
    }
}
