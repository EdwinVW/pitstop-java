package nl.pitstop.workshopmanagementapi.controllers;

import java.util.List;

import io.swagger.v3.oas.annotations.tags.Tag;
import nl.pitstop.workshopmanagementapi.repositories.CustomerRepository;
import nl.pitstop.workshopmanagementapi.repositories.VehicleRepository;
import nl.pitstop.workshopmanagementapi.repositories.model.Customer;
import nl.pitstop.workshopmanagementapi.repositories.model.Vehicle;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The reference data (customers and vehicles) replicated into the {@code WorkshopManagement} read database by the
 * WorkshopManagementEventHandler. The WebApp uses it to fill the
 * vehicle list and to look up a vehicle's owner when planning a job.
 *
 * <p>When the read database does not exist, the repository throws a {@code DatabaseNotCreatedException}, which is
 * not handled (500).
 *
 * <p>The route is lowercase ({@code /api/refdata}): Spring matches routes case-sensitively.
 */
@RestController
@RequestMapping("/api/refdata")
// Groups the operations under "RefData" in the Swagger UI; springdoc would use "ref-data-controller".
@Tag(name = "RefData")
public class RefDataController {

    private final CustomerRepository customerRepository;
    private final VehicleRepository vehicleRepository;

    public RefDataController(CustomerRepository customerRepository, VehicleRepository vehicleRepository) {
        this.customerRepository = customerRepository;
        this.vehicleRepository = vehicleRepository;
    }

    @GetMapping("/customers")
    public ResponseEntity<List<Customer>> getCustomers() {
        return ResponseEntity.ok(customerRepository.getCustomers());
    }

    @GetMapping("/customers/{customerId}")
    public ResponseEntity<Customer> getCustomerByCustomerId(@PathVariable String customerId) {
        Customer customer = customerRepository.getCustomer(customerId);
        if (customer == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(customer);
    }

    @GetMapping("/vehicles")
    public ResponseEntity<List<Vehicle>> getVehicles() {
        return ResponseEntity.ok(vehicleRepository.getVehicles());
    }

    @GetMapping("/vehicles/{licenseNumber}")
    public ResponseEntity<Vehicle> getVehicleByLicenseNumber(@PathVariable String licenseNumber) {
        Vehicle vehicle = vehicleRepository.getVehicle(licenseNumber);
        if (vehicle == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(vehicle);
    }
}
