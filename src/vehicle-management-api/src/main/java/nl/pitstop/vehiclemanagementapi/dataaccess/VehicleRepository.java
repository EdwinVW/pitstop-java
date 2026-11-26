package nl.pitstop.vehiclemanagementapi.dataaccess;

import java.util.Optional;

import nl.pitstop.vehiclemanagementapi.model.Vehicle;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Data access for vehicles. Spring Data generates the implementation.
 */
public interface VehicleRepository extends JpaRepository<Vehicle, String> {

    /**
     * A derived query ({@code WHERE LicenseNumber = ?}), so the vehicle is read from the row as stored.
     *
     * <p>Why not {@code findById}: SQL Server compares case-insensitively (default collation), so
     * {@code ab-123-c} finds {@code AB-123-C}. But {@code findById} ({@code EntityManager.find})
     * fills the key of the returned entity with the <em>requested</em> value, so the response would say
     * {@code "licenseNumber":"ab-123-c"}; this query returns the stored {@code "AB-123-C"}.
     */
    Optional<Vehicle> findByLicenseNumber(String licenseNumber);
}
