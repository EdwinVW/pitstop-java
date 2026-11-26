package nl.pitstop.invoiceservice.repositories;

import java.time.LocalDateTime;
import java.util.List;

import nl.pitstop.invoiceservice.model.Customer;
import nl.pitstop.invoiceservice.model.Invoice;
import nl.pitstop.invoiceservice.model.MaintenanceJob;

/** Storage of the customers, jobs and invoices of the InvoiceService. */
public interface InvoiceRepository {

    void registerCustomer(Customer customer);

    /** The customer, or {@code null} when it is unknown. */
    Customer getCustomer(String customerId);

    void registerMaintenanceJob(MaintenanceJob job);

    void markMaintenanceJobAsFinished(String jobId, LocalDateTime startTime, LocalDateTime endTime);

    /** All finished jobs that have not been invoiced yet, in the order the database returns them. */
    List<MaintenanceJob> getMaintenanceJobsToBeInvoiced();

    /** Stores the invoice and marks its jobs as invoiced (two statements, no transaction: known issue Q27). */
    void registerInvoice(Invoice invoice);
}
