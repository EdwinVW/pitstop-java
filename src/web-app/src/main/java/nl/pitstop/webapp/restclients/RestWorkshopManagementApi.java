package nl.pitstop.webapp.restclients;

import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

import nl.pitstop.webapp.commands.FinishMaintenanceJob;
import nl.pitstop.webapp.commands.PlanMaintenanceJob;
import nl.pitstop.webapp.configuration.ApiServiceLocations;
import nl.pitstop.webapp.models.Customer;
import nl.pitstop.webapp.models.MaintenanceJob;
import nl.pitstop.webapp.models.Vehicle;
import nl.pitstop.webapp.models.WorkshopPlanning;

/**
 * The REST client of the WorkshopManagementAPI (see {@link RestCustomerManagementApi}).
 * Only the "get one" calls map a 404 to {@code null}; the list, plan and finish calls let every
 * error status through (the controller handles the 409 of a plan).
 */
@Component
public class RestWorkshopManagementApi implements WorkshopManagementApi {

    private final WorkshopManagementApi restClient;

    public RestWorkshopManagementApi(ApiServiceLocations apiServiceLocations, RestClient.Builder restClientBuilder) {
        RestClient client = restClientBuilder
                .baseUrl(ApiServiceLocations.baseUrl(apiServiceLocations.workshopManagementApi()))
                .build();
        this.restClient = HttpServiceProxyFactory.builderFor(RestClientAdapter.create(client)).build()
                .createClient(WorkshopManagementApi.class);
    }

    @Override
    public WorkshopPlanning getWorkshopPlanning(String planningDate) {
        try {
            return restClient.getWorkshopPlanning(planningDate);
        } catch (HttpClientErrorException.NotFound ex) {
            return null;
        }
    }

    @Override
    public MaintenanceJob getMaintenanceJob(String planningDate, String jobId) {
        try {
            return restClient.getMaintenanceJob(planningDate, jobId);
        } catch (HttpClientErrorException.NotFound ex) {
            return null;
        }
    }

    @Override
    public void planMaintenanceJob(String planningDate, PlanMaintenanceJob command) {
        restClient.planMaintenanceJob(planningDate, command);
    }

    @Override
    public void finishMaintenanceJob(String planningDate, String jobId, FinishMaintenanceJob command) {
        restClient.finishMaintenanceJob(planningDate, jobId, command);
    }

    @Override
    public List<Customer> getCustomers() {
        return restClient.getCustomers();
    }

    @Override
    public Customer getCustomerById(String id) {
        try {
            return restClient.getCustomerById(id);
        } catch (HttpClientErrorException.NotFound ex) {
            return null;
        }
    }

    @Override
    public List<Vehicle> getVehicles() {
        return restClient.getVehicles();
    }

    @Override
    public Vehicle getVehicleByLicenseNumber(String licenseNumber) {
        try {
            return restClient.getVehicleByLicenseNumber(licenseNumber);
        } catch (HttpClientErrorException.NotFound ex) {
            return null;
        }
    }
}
