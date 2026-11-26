package nl.pitstop.workshopmanagementapi.domain.valueobjects;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import nl.pitstop.workshopmanagementapi.domain.core.ValueObject;

/**
 * The id of a workshop planning: its date, formatted {@code yyyy-MM-dd} (also the id in the event store).
 *
 * <p>Accessors: the text = {@link #value()}, the date = {@link #toLocalDate()}. {@code toString()} is not overridden
 * (see the known issue in the {@code WorkshopPlanningController}):
 * use {@code value()} where the id is needed as text.
 *
 * @param value the date of the planning, formatted {@code yyyy-MM-dd}
 */
public record WorkshopPlanningId(String value) implements ValueObject {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /** Creates the id of the planning of the specified date. */
    public static WorkshopPlanningId create(LocalDate date) {
        return new WorkshopPlanningId(date.format(DATE_FORMAT));
    }

    /** The date of the planning. */
    public LocalDate toLocalDate() {
        return LocalDate.parse(value, DATE_FORMAT);
    }
}
