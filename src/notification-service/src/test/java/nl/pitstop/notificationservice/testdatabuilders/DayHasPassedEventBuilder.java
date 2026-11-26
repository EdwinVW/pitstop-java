package nl.pitstop.notificationservice.testdatabuilders;

import java.util.UUID;

import nl.pitstop.notificationservice.events.DayHasPassed;

public class DayHasPassedEventBuilder {

    public DayHasPassed build() {
        return new DayHasPassed(UUID.randomUUID());
    }
}
