package nl.pitstop.webapp.restclients;

import java.util.List;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.PostExchange;
import org.springframework.web.service.annotation.PutExchange;

import nl.pitstop.webapp.commands.FinishMaintenanceJob;
import nl.pitstop.webapp.commands.PlanMaintenanceJob;
import nl.pitstop.webapp.models.Customer;
import nl.pitstop.webapp.models.MaintenanceJob;
import nl.pitstop.webapp.models.Vehicle;
import nl.pitstop.webapp.models.WorkshopPlanning;

/**
 * The WorkshopManagementAPI as the WebApp sees it (see {@link CustomerManagementApi} for the design). The customers and
 * vehicles come from the API's refdata (the replicated read model), not from the other two APIs.
 */
public interface WorkshopManagementApi {

    /** The planning of the day ({@code yyyy-MM-dd}), or {@code null} when the API answers 404. */
    @GetExchange("/workshopplanning/{planningDate}")
    WorkshopPlanning getWorkshopPlanning(@PathVariable("planningDate") String planningDate);

    /** The job, or {@code null} when the API answers 404. */
    @GetExchange("/workshopplanning/{planningDate}/jobs/{jobId}")
    MaintenanceJob getMaintenanceJob(@PathVariable("planningDate") String planningDate,
            @PathVariable("jobId") String jobId);

    // No RegisterPlanning call (known issues Q6 and Q11): the WorkshopManagementAPI has no such endpoint;
    // plannings are created implicitly by the first job of a day.

    @PostExchange("/workshopplanning/{planningDate}/jobs")
    void planMaintenanceJob(@PathVariable("planningDate") String planningDate,
            @RequestBody PlanMaintenanceJob command);

    @PutExchange("/workshopplanning/{planningDate}/jobs/{jobId}/finish")
    void finishMaintenanceJob(@PathVariable("planningDate") String planningDate, @PathVariable("jobId") String jobId,
            @RequestBody FinishMaintenanceJob command);

    @GetExchange("/refdata/customers")
    List<Customer> getCustomers();

    /** The customer, or {@code null} when the API answers 404. */
    @GetExchange("/refdata/customers/{id}")
    Customer getCustomerById(@PathVariable("id") String id);

    @GetExchange("/refdata/vehicles")
    List<Vehicle> getVehicles();

    /** The vehicle, or {@code null} when the API answers 404. */
    @GetExchange("/refdata/vehicles/{id}")
    Vehicle getVehicleByLicenseNumber(@PathVariable("id") String licenseNumber);
}
