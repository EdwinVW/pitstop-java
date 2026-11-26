package nl.pitstop.customermanagementapi.dataaccess;

import java.util.Optional;

import nl.pitstop.customermanagementapi.model.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Data access for customers. Spring Data generates the implementation.
 */
public interface CustomerRepository extends JpaRepository<Customer, String> {

    /**
     * A derived query ({@code WHERE CustomerId = ?}), so the customer is read from the row as stored.
     *
     * <p>Why not {@code findById}: SQL Server compares case-insensitively (default collation), so
     * {@code 3F8A...} finds {@code 3f8a...}. But {@code findById} ({@code EntityManager.find})
     * fills the key of the returned entity with the <em>requested</em> value, so the response would echo
     * {@code "customerId":"3F8A..."}; this query returns the stored value.
     */
    Optional<Customer> findByCustomerId(String customerId);
}
