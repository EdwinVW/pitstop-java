package nl.pitstop.invoiceservice.model;

import java.time.LocalDateTime;

import nl.pitstop.invoiceservice.events.MaintenanceJobPlanned;

/**
 * A maintenance job as the InvoiceService tracks it: registered when planned, then marked as finished (with
 * the actual start and end time), and finally marked as invoiced. The state changes happen in the database
 * (SQL {@code update}s), never on this object, so it is a record. The components follow the column order of
 * the {@code MaintenanceJob} table, so {@code select *} maps by name.
 *
 * @param startTime the actual start time; {@code null} until the job is finished
 * @param endTime   the actual end time; {@code null} until the job is finished
 */
public record MaintenanceJob(String jobId, String licenseNumber, String customerId, String description,
        LocalDateTime startTime, LocalDateTime endTime, boolean finished, boolean invoiceSent) {

    /** A newly planned job: no times yet, not finished and not invoiced. */
    public static MaintenanceJob createFrom(MaintenanceJobPlanned source) {
        return new MaintenanceJob(
                source.jobId(),
                source.vehicleInfo().licenseNumber(),
                source.customerInfo().id(),
                source.description(),
                null,
                null,
                false,
                false);
    }
}
