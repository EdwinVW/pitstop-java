package nl.pitstop.workshopmanagementapi.commandhandlers;

import java.time.LocalDate;
import java.util.List;

import nl.pitstop.infrastructure.messaging.MessagePublisher;
import nl.pitstop.workshopmanagementapi.commands.FinishMaintenanceJob;
import nl.pitstop.workshopmanagementapi.domain.entities.WorkshopPlanning;
import nl.pitstop.workshopmanagementapi.domain.valueobjects.WorkshopPlanningId;
import nl.pitstop.workshopmanagementapi.events.WorkshopPlanningEvent;
import nl.pitstop.workshopmanagementapi.repositories.EventSourceRepository;
import org.springframework.stereotype.Component;

/**
 * Handles {@link FinishMaintenanceJob}: get the planning of the day, finish the job, store the new event and
 * publish it.
 *
 * <p>No separate interface: it has one implementation, and Mockito mocks the class just as well. A singleton;
 * it holds no per-request state.
 */
@Component
public class FinishMaintenanceJobCommandHandler {

    private final MessagePublisher messagePublisher;
    private final EventSourceRepository<WorkshopPlanning> planningRepository;

    public FinishMaintenanceJobCommandHandler(MessagePublisher messagePublisher,
            EventSourceRepository<WorkshopPlanning> planningRepository) {
        this.messagePublisher = messagePublisher;
        this.planningRepository = planningRepository;
    }

    /**
     * Finishes the job with the command's {@code jobId} (known issue Q23: the caller's route id plays no part).
     *
     * @return the planning, or {@code null} when there is no planning for the date
     * @throws nl.pitstop.workshopmanagementapi.domain.exceptions.MaintenanceJobNotFoundException when the planning
     *         has no such job (the API returns 500, known issue Q2)
     * @throws nl.pitstop.workshopmanagementapi.domain.exceptions.BusinessRuleViolationException when the job is
     *         already finished (500 as well, Q2)
     * @throws nl.pitstop.workshopmanagementapi.repositories.ConcurrencyException when the planning was changed
     *         concurrently
     */
    public WorkshopPlanning handleCommand(LocalDate planningDate, FinishMaintenanceJob command) {
        // get planning
        WorkshopPlanningId aggregateId = WorkshopPlanningId.create(planningDate);
        WorkshopPlanning planning = planningRepository.getById(aggregateId.value());
        if (planning == null) {
            return null;
        }

        // handle command
        planning.finishMaintenanceJob(command);

        // persist
        List<WorkshopPlanningEvent> events = planning.getEvents();
        planningRepository.save(planning.getId().value(), planning.getOriginalVersion(), planning.getVersion(),
                events);

        // publish event
        // Known issue (Q15): save + publish without an outbox, see PlanMaintenanceJobCommandHandler.
        for (WorkshopPlanningEvent e : events) {
            messagePublisher.publishMessage(e.messageType(), e, "");
        }

        // return result
        return planning;
    }
}
