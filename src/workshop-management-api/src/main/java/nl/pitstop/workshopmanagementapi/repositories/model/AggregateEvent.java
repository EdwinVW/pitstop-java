package nl.pitstop.workshopmanagementapi.repositories.model;

import java.time.LocalDateTime;

/**
 * A row of the event-store table {@code WorkshopPlanningEvent}: one stored event of an aggregate.
 *
 * @param id          the aggregate id
 * @param version     the version of the aggregate after this event (1, 2, ...)
 * @param timestamp   when the event was stored (local time)
 * @param messageType the type of the event (its simple class name), the key of the event-type registry
 * @param eventData   the event as indented JSON
 */
public record AggregateEvent(String id, int version, LocalDateTime timestamp, String messageType, String eventData) {
}
