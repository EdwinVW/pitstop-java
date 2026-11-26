package nl.pitstop.invoiceservice.testdatabuilders;

import java.util.UUID;

import nl.pitstop.invoiceservice.events.DayHasPassed;

public class DayHasPassedEventBuilder {

    public DayHasPassed build() {
        return new DayHasPassed(UUID.randomUUID());
    }
}
