package nl.pitstop.notificationservice.repositories;

import java.time.LocalDateTime;
import java.util.List;

import nl.pitstop.notificationservice.model.Customer;
import nl.pitstop.notificationservice.model.MaintenanceJob;

/** Storage of the customers and planned jobs the NotificationService needs. */
public interface NotificationRepository {

    void registerCustomer(Customer customer);

    void registerMaintenanceJob(MaintenanceJob job);

    /** All jobs that start on the date of {@code date} (the time part is ignored). */
    List<MaintenanceJob> getMaintenanceJobsForToday(LocalDateTime date);

    /** The customer, or {@code null} when it is unknown. */
    Customer getCustomer(String customerId);

    void removeMaintenanceJobs(List<String> jobIds);
}
