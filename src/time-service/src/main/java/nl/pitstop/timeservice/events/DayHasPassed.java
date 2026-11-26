package nl.pitstop.timeservice.events;

import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Event;

/**
 * Published by the {@link nl.pitstop.timeservice.TimeWorker} when a day has passed: the trigger for the
 * reminders (NotificationService) and invoices (InvoiceService).
 * Wire format: {@code contracts/samples/DayHasPassed.json} (only the base fields).
 *
 * <p>Known issue (Q20): the event carries no date, so a consumer cannot tell which day has passed.
 */
public record DayHasPassed(UUID messageId, String messageType) implements Event {

    /** Convenience constructor that fills {@code messageType} with the class name. */
    public DayHasPassed(UUID messageId) {
        this(messageId, DayHasPassed.class.getSimpleName());
    }
}
