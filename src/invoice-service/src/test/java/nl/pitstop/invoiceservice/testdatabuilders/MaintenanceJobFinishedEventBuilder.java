package nl.pitstop.invoiceservice.testdatabuilders;

import java.time.LocalDateTime;
import java.util.UUID;

import nl.pitstop.invoiceservice.events.MaintenanceJobFinished;
import nl.pitstop.invoiceservice.testutils.TestDataPrimitives;

/**
 * Builds a {@link MaintenanceJobFinished} event.
 */
public class MaintenanceJobFinishedEventBuilder {

    private String jobId;
    private LocalDateTime startTime;
    private LocalDateTime endTime;

    public MaintenanceJobFinishedEventBuilder() {
        setDefaults();
    }

    public String getJobId() {
        return jobId;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public MaintenanceJobFinishedEventBuilder withJobId(String jobId) {
        this.jobId = jobId;
        return this;
    }

    public MaintenanceJobFinishedEventBuilder withStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
        return this;
    }

    public MaintenanceJobFinishedEventBuilder withEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
        return this;
    }

    public MaintenanceJobFinished build() {
        return new MaintenanceJobFinished(UUID.randomUUID(), jobId, startTime, endTime);
    }

    private void setDefaults() {
        jobId = TestDataPrimitives.randomGuid();
        TestDataPrimitives.Timeslot timeslot = TestDataPrimitives.randomTimeslot();
        startTime = timeslot.start();
        endTime = timeslot.end();
    }
}
