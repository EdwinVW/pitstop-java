package nl.pitstop.workshopmanagementapi.testdatabuilders;

import java.time.LocalDateTime;
import java.util.UUID;

import nl.pitstop.workshopmanagementapi.commands.FinishMaintenanceJob;
import nl.pitstop.workshopmanagementapi.testutils.TestDataPrimitives;

public class FinishMaintenanceJobCommandBuilder {

    private UUID jobId;
    private LocalDateTime actualStartTime;
    private LocalDateTime actualEndTime;
    private String notes;

    public FinishMaintenanceJobCommandBuilder() {
        setDefaults();
    }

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

    public FinishMaintenanceJobCommandBuilder withJobId(UUID jobId) {
        this.jobId = jobId;
        return this;
    }

    public FinishMaintenanceJobCommandBuilder withActualStartTime(LocalDateTime startTime) {
        this.actualStartTime = startTime;
        return this;
    }

    public FinishMaintenanceJobCommandBuilder withActualEndTime(LocalDateTime endTime) {
        this.actualEndTime = endTime;
        return this;
    }

    public FinishMaintenanceJobCommandBuilder withNotes(String notes) {
        this.notes = notes;
        return this;
    }

    public FinishMaintenanceJob build() {
        return new FinishMaintenanceJob(UUID.randomUUID(), jobId, actualStartTime, actualEndTime, notes);
    }

    private void setDefaults() {
        jobId = UUID.randomUUID();
        TestDataPrimitives.TimeRange timeslot = TestDataPrimitives.randomTimeslot();
        actualStartTime = timeslot.start();
        actualEndTime = timeslot.end();
        notes = TestDataPrimitives.randomDescription();
    }
}
