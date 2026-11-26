package nl.pitstop.workshopmanagementeventhandler.dataaccess;

import nl.pitstop.workshopmanagementeventhandler.model.Vehicle;
import org.springframework.data.jpa.repository.JpaRepository;

/** Data access for the {@code Vehicle} table of the read model. Spring Data generates the implementation. */
public interface VehicleRepository extends JpaRepository<Vehicle, String> {
}
