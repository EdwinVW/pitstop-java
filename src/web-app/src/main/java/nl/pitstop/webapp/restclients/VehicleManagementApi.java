package nl.pitstop.webapp.restclients;

import java.util.List;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.PostExchange;

import nl.pitstop.webapp.commands.RegisterVehicle;
import nl.pitstop.webapp.models.Vehicle;

/**
 * The VehicleManagementAPI as the WebApp sees it (see {@link CustomerManagementApi} for the design).
 */
public interface VehicleManagementApi {

    @GetExchange("/vehicles")
    List<Vehicle> getVehicles();

    /** The vehicle, or {@code null} when the API answers 404. */
    @GetExchange("/vehicles/{id}")
    Vehicle getVehicleByLicenseNumber(@PathVariable("id") String licenseNumber);

    @PostExchange("/vehicles")
    void registerVehicle(@RequestBody RegisterVehicle command);
}
