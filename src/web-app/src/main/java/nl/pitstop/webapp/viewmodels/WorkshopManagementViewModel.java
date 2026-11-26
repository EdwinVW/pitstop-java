package nl.pitstop.webapp.viewmodels;

import java.time.LocalDateTime;
import java.util.List;

import nl.pitstop.webapp.models.MaintenanceJob;

/** Model of the workshop planning of one day. */
public record WorkshopManagementViewModel(LocalDateTime date, List<MaintenanceJob> maintenanceJobs) {
}
