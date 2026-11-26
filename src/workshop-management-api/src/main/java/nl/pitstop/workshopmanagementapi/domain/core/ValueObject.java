package nl.pitstop.workshopmanagementapi.domain.core;

/**
 * Marker for a value object in the domain (DDD): an immutable object without identity, equal to
 * another value object of the same type when all its values are equal.
 *
 * <p>Value objects are <b>records</b>: a record already gets {@code equals}/{@code hashCode} over all its
 * components (and only equals an instance of the same record type). Records cannot extend a class, so this
 * is a marker interface that documents the intent. Compare value objects with {@code equals} or
 * {@code Objects.equals} (null-safe), never with {@code ==}.
 */
public interface ValueObject {
}
