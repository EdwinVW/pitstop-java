package nl.pitstop.workshopmanagementapi.events;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * The planning of a workshop day was created (by planning the first job of that day).
 *
 * @param date the planning date at midnight (a date-time on the wire, hence {@code LocalDateTime})
 */
public record WorkshopPlanningCreated(UUID messageId, String messageType, LocalDateTime date)
        implements WorkshopPlanningEvent {

    /** Creates the event with {@code messageType} set to the simple class name. */
    public WorkshopPlanningCreated(UUID messageId, LocalDateTime date) {
        this(messageId, WorkshopPlanningCreated.class.getSimpleName(), date);
    }
}
