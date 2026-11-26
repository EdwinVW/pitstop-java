package nl.pitstop.workshopmanagementapi.domain.valueobjects;

import java.time.LocalDateTime;

import nl.pitstop.workshopmanagementapi.domain.core.ValueObject;
import nl.pitstop.workshopmanagementapi.domain.exceptions.InvalidValueException;

/**
 * A period of time with a start and an end; the start must be before the end.
 *
 * <p>Note for serialization: Jackson would pick up {@link #isWithinOneDay()} as a property
 * ({@code withinOneDay}); domain objects are mapped to DTOs before they are serialized, so this is not an issue.
 *
 * @param startTime the start of the timeslot
 * @param endTime   the end of the timeslot
 */
public record Timeslot(LocalDateTime startTime, LocalDateTime endTime) implements ValueObject {

    /** Validates the input; a record cannot be created with a start-time that is not before the end-time. */
    public Timeslot {
        validateInput(startTime, endTime);
    }

    /**
     * Creates a timeslot (equivalent to the constructor).
     *
     * @throws InvalidValueException when the start-time is not before the end-time
     */
    public static Timeslot create(LocalDateTime startTime, LocalDateTime endTime) {
        return new Timeslot(startTime, endTime);
    }

    /**
     * Returns a copy with another start-time (currently unused).
     * Named {@code with...} because it does not change this (immutable) timeslot.
     */
    public Timeslot withStartTime(LocalDateTime startTime) {
        return Timeslot.create(startTime, endTime);
    }

    /**
     * Returns a copy with another end-time (currently unused).
     * Named {@code with...} because it does not change this (immutable) timeslot.
     */
    public Timeslot withEndTime(LocalDateTime endTime) {
        return Timeslot.create(startTime, endTime);
    }

    /** Whether the start and the end fall on the same date. */
    public boolean isWithinOneDay() {
        return startTime.toLocalDate().equals(endTime.toLocalDate());
    }

    /**
     * Whether this timeslot overlaps with the specified period; touching endpoints do not overlap.
     *
     * @throws InvalidValueException when the specified start-time is not before the specified end-time
     */
    public boolean overlapsWith(LocalDateTime startTime, LocalDateTime endTime) {
        return overlapsWith(Timeslot.create(startTime, endTime));
    }

    /** Whether this timeslot overlaps with the other one; touching endpoints do not overlap. */
    public boolean overlapsWith(Timeslot other) {
        return startTime.isBefore(other.endTime) && endTime.isAfter(other.startTime);
    }

    private static void validateInput(LocalDateTime startTime, LocalDateTime endTime) {
        // Also rejects equal times, despite the wording of the message.
        // A null time throws a NullPointerException.
        if (!startTime.isBefore(endTime)) {
            throw new InvalidValueException("The specified start-time may not be after the specified end-time.");
        }
    }
}
