package nl.pitstop.invoiceservice.testdatabuilders;

import java.time.LocalDateTime;

import nl.pitstop.invoiceservice.model.MaintenanceJob;
import nl.pitstop.invoiceservice.testutils.TestDataPrimitives;

/**
 * Builds a {@link MaintenanceJob}.
 * Defaults represent a finished job that is ready to be invoiced (StartTime, EndTime set, Finished=true).
 */
public class MaintenanceJobBuilder {

    private String jobId;
    private String customerId;
    private String licenseNumber;
    private String description;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private boolean finished;
    private boolean invoiceSent;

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

    public String getDescription() {
        return description;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public boolean isFinished() {
        return finished;
    }

    public boolean isInvoiceSent() {
        return invoiceSent;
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

    public MaintenanceJobBuilder withDescription(String description) {
        this.description = description;
        return this;
    }

    public MaintenanceJobBuilder withStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
        return this;
    }

    public MaintenanceJobBuilder withEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
        return this;
    }

    public MaintenanceJobBuilder withFinished(boolean finished) {
        this.finished = finished;
        return this;
    }

    public MaintenanceJobBuilder withInvoiceSent(boolean invoiceSent) {
        this.invoiceSent = invoiceSent;
        return this;
    }

    public MaintenanceJob build() {
        return new MaintenanceJob(jobId, licenseNumber, customerId, description, startTime, endTime, finished,
                invoiceSent);
    }

    private void setDefaults() {
        jobId = TestDataPrimitives.randomGuid();
        customerId = TestDataPrimitives.randomGuid();
        licenseNumber = TestDataPrimitives.generateRandomLicenseNumber();
        description = TestDataPrimitives.randomDescription();
        TestDataPrimitives.Timeslot timeslot = TestDataPrimitives.randomTimeslot();
        startTime = timeslot.start();
        endTime = timeslot.end();
        finished = true;
        invoiceSent = false;
    }
}
