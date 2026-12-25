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
     * <p>Why not {@code findById}: {@code findById} ({@code EntityManager.find}) fills the key of the
     * returned entity with the <em>requested</em> value instead of the stored one. PostgreSQL compares
     * case-sensitively, so today both are equal; this query keeps the API correct should the comparison
     * ever become case-insensitive (e.g. a case-insensitive collation).
     */
    Optional<Customer> findByCustomerId(String customerId);
}
