package nl.pitstop.workshopmanagementapi.testdatabuilders;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import nl.pitstop.workshopmanagementapi.events.WorkshopPlanningCreated;

public class WorkshopPlanningCreatedEventBuilder {

    private LocalDateTime date;

    public WorkshopPlanningCreatedEventBuilder() {
        setDefaults();
    }

    public LocalDateTime getDate() {
        return date;
    }

    public WorkshopPlanningCreatedEventBuilder withDate(LocalDateTime date) {
        this.date = date;
        return this;
    }

    public WorkshopPlanningCreated build() {
        return new WorkshopPlanningCreated(UUID.randomUUID(), date);
    }

    private void setDefaults() {
        // Today at midnight.
        date = LocalDate.now().atStartOfDay();
    }
}
