package nl.pitstop.workshopmanagementapi.commandhandlers;

import java.time.LocalDate;
import java.util.List;

import nl.pitstop.infrastructure.messaging.MessagePublisher;
import nl.pitstop.workshopmanagementapi.commands.PlanMaintenanceJob;
import nl.pitstop.workshopmanagementapi.domain.entities.WorkshopPlanning;
import nl.pitstop.workshopmanagementapi.domain.valueobjects.WorkshopPlanningId;
import nl.pitstop.workshopmanagementapi.events.WorkshopPlanningEvent;
import nl.pitstop.workshopmanagementapi.repositories.EventSourceRepository;
import org.springframework.stereotype.Component;

/**
 * Handles {@link PlanMaintenanceJob}: get or create the planning of the day, plan the job, store the new events and
 * publish them.
 *
 * <p>No separate interface: it has one implementation, and Mockito mocks the class just as well. A singleton;
 * it holds no per-request state.
 */
@Component
public class PlanMaintenanceJobCommandHandler {

    private final MessagePublisher messagePublisher;
    private final EventSourceRepository<WorkshopPlanning> planningRepository;

    public PlanMaintenanceJobCommandHandler(MessagePublisher messagePublisher,
            EventSourceRepository<WorkshopPlanning> planningRepository) {
        this.messagePublisher = messagePublisher;
        this.planningRepository = planningRepository;
    }

    /**
     * @return the planning with the new job (never {@code null}: a missing planning is created)
     * @throws nl.pitstop.workshopmanagementapi.domain.exceptions.BusinessRuleViolationException when a business rule
     *         is violated (nothing is stored or published)
     * @throws nl.pitstop.workshopmanagementapi.repositories.ConcurrencyException when the planning was changed
     *         concurrently (nothing is stored or published)
     */
    public WorkshopPlanning handleCommand(LocalDate planningDate, PlanMaintenanceJob command) {
        // get or create workshop-planning
        WorkshopPlanningId aggregateId = WorkshopPlanningId.create(planningDate);
        WorkshopPlanning planning = planningRepository.getById(aggregateId.value());
        if (planning == null) {
            planning = WorkshopPlanning.create(planningDate);
        }

        // handle command
        planning.planMaintenanceJob(command);

        // persist
        List<WorkshopPlanningEvent> events = planning.getEvents();
        planningRepository.save(planning.getId().value(), planning.getOriginalVersion(), planning.getVersion(),
                events);

        // publish event
        // Known issue (Q15): the events are published after the save, without an outbox: if a publish
        // fails, the events are stored but (some) not published, and the client gets a 500.
        for (WorkshopPlanningEvent e : events) {
            messagePublisher.publishMessage(e.messageType(), e, "");
        }

        // return result
        return planning;
    }
}
