package nl.pitstop.workshopmanagementapi.events;

import nl.pitstop.infrastructure.messaging.Event;

/**
 * The events of the {@code WorkshopPlanning} aggregate: the ones it raises, stores in the event store and
 * replays. Sealed, so {@code WorkshopPlanning.when(...)} can use an exhaustive pattern-matching
 * {@code switch}, and the
 * permitted subclasses are the complete, compiler-checked list of event types for the event store.
 */
public sealed interface WorkshopPlanningEvent extends Event
        permits WorkshopPlanningCreated, MaintenanceJobPlanned, MaintenanceJobFinished {
}
