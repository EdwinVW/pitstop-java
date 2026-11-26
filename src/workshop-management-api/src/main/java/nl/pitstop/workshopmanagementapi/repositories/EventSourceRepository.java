package nl.pitstop.workshopmanagementapi.repositories;

import java.util.List;

import nl.pitstop.infrastructure.messaging.Event;

/**
 * Stores and restores event-sourced aggregates (blocking calls).
 *
 * @param <T> the type of the aggregate
 */
public interface EventSourceRepository<T> {

    /**
     * Restores an aggregate by replaying its stored events.
     *
     * @param id the id of the aggregate (for a workshop planning: its date, {@code yyyy-MM-dd})
     * @return the aggregate, or {@code null} when it does not exist
     */
    T getById(String id);

    /**
     * Stores the new events of an aggregate, with optimistic concurrency.
     *
     * @param id              the id of the aggregate
     * @param originalVersion the version the aggregate had when it was restored (0 for a new one)
     * @param newVersion      the version after the new events
     * @param newEvents       the new events, in order; they get the versions {@code originalVersion + 1 ...}
     * @throws ConcurrencyException when the stored version is no longer {@code originalVersion}
     */
    void save(String id, int originalVersion, int newVersion, List<? extends Event> newEvents);
}
