package nl.pitstop.workshopmanagementeventhandler.dataaccess;

import nl.pitstop.workshopmanagementeventhandler.model.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

/** Data access for the {@code Customer} table of the read model. Spring Data generates the implementation. */
public interface CustomerRepository extends JpaRepository<Customer, String> {
}
