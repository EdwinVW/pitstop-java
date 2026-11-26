package nl.pitstop.infrastructure.messaging.testmessages;

import java.time.LocalDateTime;
import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Event;

/** {@code date} is the planning date at midnight, hence a {@code LocalDateTime}. */
public record WorkshopPlanningCreated(UUID messageId, String messageType, LocalDateTime date) implements Event {

    public WorkshopPlanningCreated(UUID messageId, LocalDateTime date) {
        this(messageId, WorkshopPlanningCreated.class.getSimpleName(), date);
    }
}
