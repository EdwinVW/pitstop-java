package nl.pitstop.notificationservice.events;

import java.util.UUID;

import nl.pitstop.infrastructure.messaging.Event;

public record DayHasPassed(UUID messageId, String messageType) implements Event {

    public DayHasPassed(UUID messageId) {
        this(messageId, DayHasPassed.class.getSimpleName());
    }
}
