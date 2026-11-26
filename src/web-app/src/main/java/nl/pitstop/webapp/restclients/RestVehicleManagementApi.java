package nl.pitstop.webapp.restclients;

import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

import nl.pitstop.webapp.commands.RegisterVehicle;
import nl.pitstop.webapp.configuration.ApiServiceLocations;
import nl.pitstop.webapp.models.Vehicle;

/**
 * The REST client of the VehicleManagementAPI (see {@link RestCustomerManagementApi}).
 */
@Component
public class RestVehicleManagementApi implements VehicleManagementApi {

    private final VehicleManagementApi restClient;

    public RestVehicleManagementApi(ApiServiceLocations apiServiceLocations, RestClient.Builder restClientBuilder) {
        RestClient client = restClientBuilder
                .baseUrl(ApiServiceLocations.baseUrl(apiServiceLocations.vehicleManagementApi()))
                .build();
        this.restClient = HttpServiceProxyFactory.builderFor(RestClientAdapter.create(client)).build()
                .createClient(VehicleManagementApi.class);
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

    @Override
    public void registerVehicle(RegisterVehicle command) {
        restClient.registerVehicle(command);
    }
}
