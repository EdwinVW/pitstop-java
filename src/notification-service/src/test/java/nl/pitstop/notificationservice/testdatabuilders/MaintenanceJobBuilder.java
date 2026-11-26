package nl.pitstop.notificationservice.testdatabuilders;

import java.time.LocalDateTime;

import nl.pitstop.notificationservice.model.MaintenanceJob;
import nl.pitstop.notificationservice.testutils.TestDataPrimitives;

/**
 * Builds a {@link MaintenanceJob}. Defaults represent a job planned for today.
 */
public class MaintenanceJobBuilder {

    private String jobId;
    private String customerId;
    private String licenseNumber;
    private LocalDateTime startTime;
    private String description;

    public MaintenanceJobBuilder() {
        setDefaults();
    }

    public String getJobId() {
        return jobId;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getLicenseNumber() {
        return licenseNumber;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public String getDescription() {
        return description;
    }

    public MaintenanceJobBuilder withJobId(String jobId) {
        this.jobId = jobId;
        return this;
    }

    public MaintenanceJobBuilder withCustomerId(String customerId) {
        this.customerId = customerId;
        return this;
    }

    public MaintenanceJobBuilder withLicenseNumber(String licenseNumber) {
        this.licenseNumber = licenseNumber;
        return this;
    }

    public MaintenanceJobBuilder withStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
        return this;
    }

    public MaintenanceJobBuilder withDescription(String description) {
        this.description = description;
        return this;
    }

    public MaintenanceJob build() {
        return new MaintenanceJob(jobId, licenseNumber, customerId, startTime, description);
    }

    private void setDefaults() {
        jobId = TestDataPrimitives.randomGuid();
        customerId = TestDataPrimitives.randomGuid();
        licenseNumber = TestDataPrimitives.generateRandomLicenseNumber();
        startTime = TestDataPrimitives.randomTimeslot().start();
        description = TestDataPrimitives.randomDescription();
    }
}
