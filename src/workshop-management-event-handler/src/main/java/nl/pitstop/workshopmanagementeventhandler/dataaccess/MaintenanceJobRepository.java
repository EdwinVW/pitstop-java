package nl.pitstop.workshopmanagementeventhandler.dataaccess;

import java.util.UUID;

import nl.pitstop.workshopmanagementeventhandler.model.MaintenanceJob;
import org.springframework.data.jpa.repository.JpaRepository;

/** Data access for the {@code MaintenanceJob} table of the read model. Spring Data generates the implementation. */
public interface MaintenanceJobRepository extends JpaRepository<MaintenanceJob, UUID> {
}
