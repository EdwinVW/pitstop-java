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
     * <p>Why not {@code findById}: {@code findById} ({@code EntityManager.find}) fills the key of the
     * returned entity with the <em>requested</em> value instead of the stored one. PostgreSQL compares
     * case-sensitively and the controller upper-cases the license number before the lookup, so today both are
     * equal; this query keeps the API correct should the comparison ever become case-insensitive.
     */
    Optional<Vehicle> findByLicenseNumber(String licenseNumber);
}
