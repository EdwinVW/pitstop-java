package nl.pitstop.workshopmanagementapi.testdatabuilders;

import java.time.LocalDateTime;
import java.util.UUID;

import nl.pitstop.workshopmanagementapi.events.MaintenanceJobFinished;

/** Has no defaults: set every value the test needs. */
public class MaintenanceJobFinishedEventBuilder {

    private UUID jobId;
    private LocalDateTime actualStartTime;
    private LocalDateTime actualEndTime;
    private String notes;

    public UUID getJobId() {
        return jobId;
    }

    public LocalDateTime getActualStartTime() {
        return actualStartTime;
    }

    public LocalDateTime getActualEndTime() {
        return actualEndTime;
    }

    public String getNotes() {
        return notes;
    }

    public MaintenanceJobFinishedEventBuilder withJobId(UUID jobId) {
        this.jobId = jobId;
        return this;
    }

    public MaintenanceJobFinishedEventBuilder withActualStartTime(LocalDateTime startTime) {
        this.actualStartTime = startTime;
        return this;
    }

    public MaintenanceJobFinishedEventBuilder withActualEndTime(LocalDateTime endTime) {
        this.actualEndTime = endTime;
        return this;
    }

    public MaintenanceJobFinishedEventBuilder withNotes(String notes) {
        this.notes = notes;
        return this;
    }

    public MaintenanceJobFinished build() {
        return new MaintenanceJobFinished(UUID.randomUUID(), jobId, actualStartTime, actualEndTime, notes);
    }
}
