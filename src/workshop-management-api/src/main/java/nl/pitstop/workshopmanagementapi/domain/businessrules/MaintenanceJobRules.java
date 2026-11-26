package nl.pitstop.workshopmanagementapi.domain.businessrules;

import nl.pitstop.workshopmanagementapi.commands.PlanMaintenanceJob;
import nl.pitstop.workshopmanagementapi.domain.entities.MaintenanceJob;
import nl.pitstop.workshopmanagementapi.domain.exceptions.BusinessRuleViolationException;
import nl.pitstop.workshopmanagementapi.domain.exceptions.InvalidValueException;
import nl.pitstop.workshopmanagementapi.domain.valueobjects.Timeslot;

/**
 * The business rules for a single maintenance job: static methods that take the job as their first parameter.
 */
public final class MaintenanceJobRules {

    private MaintenanceJobRules() {
    }

    /**
     * The start and the end of a planned job must fall on the same day.
     *
     * @throws BusinessRuleViolationException when they do not
     * @throws InvalidValueException          when the start-time is not before the end-time (checked first,
     *                                        because the rule creates a {@link Timeslot})
     */
    public static void plannedMaintenanceJobShouldFallWithinOneBusinessDay(PlanMaintenanceJob command) {
        if (!Timeslot.create(command.startTime(), command.endTime()).isWithinOneDay()) {
            throw new BusinessRuleViolationException(
                    "Start-time and end-time of a Maintenance Job must be within a 1 day.");
        }
    }

    /**
     * A finished job can not be finished again.
     *
     * @throws BusinessRuleViolationException when the job is already finished
     */
    public static void finishedMaintenanceJobCanNotBeFinished(MaintenanceJob job) {
        if ("Completed".equals(job.getStatus())) {
            throw new BusinessRuleViolationException("An already finished job can not be finished.");
        }
    }
}
