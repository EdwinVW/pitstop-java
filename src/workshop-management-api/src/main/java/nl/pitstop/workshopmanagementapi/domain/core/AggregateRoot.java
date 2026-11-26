package nl.pitstop.workshopmanagementapi.domain.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import nl.pitstop.infrastructure.messaging.Event;

/**
 * The root of a domain aggregate (DDD) whose state is event-sourced. An aggregate root is always an entity.
 *
 * <p>State changes only through events: a command method checks the business rules and calls
 * {@link #raiseEvent}, which applies the event with {@link #when} and keeps it in a list, so it can be
 * stored in the event store and published ({@link #getEvents}). An aggregate is restored from the event
 * store by replaying its history with {@link #replayEvents}.
 *
 * <p>Design notes:
 * <ul>
 *   <li>A second type parameter {@code E} (the aggregate's event type, a {@code sealed interface}) drives
 *       the event dispatch: the subclass implements {@code when(E)} with an exhaustive
 *       pattern-matching {@code switch}, so the compiler checks that every event type is handled.</li>
 *   <li>Replaying is a protected method that the subclass constructor calls, instead of a base-class
 *       constructor. A base-class constructor that calls the overridable {@code when} would run it before
 *       the subclass's field initializers (which would then silently overwrite the replayed state).</li>
 * </ul>
 * In a real-world project, this class would be shared over domains in a library.
 *
 * @param <I> the type of the id of the aggregate
 * @param <E> the type of the events of the aggregate
 */
public abstract class AggregateRoot<I, E extends Event> extends Entity<I> {

    /** The events that occurred while handling commands (not the replayed ones). */
    private final List<E> events = new ArrayList<>();

    /** The current version, after handling any commands. */
    private int version;

    /** The version after replaying all events from the event store. */
    private int originalVersion;

    /**
     * Creates an empty aggregate (version 0).
     *
     * @param id the unique id of the aggregate root
     */
    protected AggregateRoot(I id) {
        super(id);
    }

    /**
     * Restores the state by replaying the events from the event store; each replayed event increases both
     * {@link #getOriginalVersion()} and {@link #getVersion()}. Call this only from the constructor of the
     * subclass, right after {@code super(id)}.
     *
     * @param history the events to replay, in version order
     */
    protected final void replayEvents(List<? extends E> history) {
        for (E event : history) {
            when(event);
            originalVersion++;
            version++;
        }
    }

    /** The events that occurred while handling commands, in order (a read-only view). */
    public List<E> getEvents() {
        return Collections.unmodifiableList(events);
    }

    /** Clears the list of events that occurred while handling commands. */
    public void clearEvents() {
        events.clear();
    }

    /** The current version, after handling any commands. */
    public int getVersion() {
        return version;
    }

    /** The original version: the version after replaying all events from the event store. */
    public int getOriginalVersion() {
        return originalVersion;
    }

    /**
     * Lets the aggregate handle the event, and keeps it so it can be used outside the aggregate
     * (persisted, published, ...). Use {@link #getEvents()} to retrieve the events.
     *
     * @param event the event to handle
     */
    protected final void raiseEvent(E event) {
        // let the derived aggregate handle the event
        when(event);

        // save the event so it can be published outside the aggregate
        events.add(event);
        version++;
    }

    /**
     * Applies an event to the state of the aggregate. Implement this with an exhaustive pattern-matching
     * {@code switch} over the sealed event type.
     *
     * <p>Caution: this is also called while replaying events to restore state, so it must not execute any
     * checks that could fail, nor have side effects.
     *
     * @param event the event to apply
     */
    protected abstract void when(E event);
}
