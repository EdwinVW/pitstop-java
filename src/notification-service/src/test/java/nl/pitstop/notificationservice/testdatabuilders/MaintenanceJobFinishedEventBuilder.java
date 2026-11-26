package nl.pitstop.notificationservice.testdatabuilders;

import java.util.UUID;

import nl.pitstop.notificationservice.events.MaintenanceJobFinished;
import nl.pitstop.notificationservice.testutils.TestDataPrimitives;

public class MaintenanceJobFinishedEventBuilder {

    private String jobId;

    public MaintenanceJobFinishedEventBuilder() {
        setDefaults();
    }

    public String getJobId() {
        return jobId;
    }

    public MaintenanceJobFinishedEventBuilder withJobId(String jobId) {
        this.jobId = jobId;
        return this;
    }

    public MaintenanceJobFinished build() {
        return new MaintenanceJobFinished(UUID.randomUUID(), jobId);
    }

    private void setDefaults() {
        jobId = TestDataPrimitives.randomGuid();
    }
}
