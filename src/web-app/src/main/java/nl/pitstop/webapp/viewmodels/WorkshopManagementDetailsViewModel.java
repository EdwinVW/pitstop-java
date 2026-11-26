package nl.pitstop.webapp.viewmodels;

import java.time.LocalDateTime;

import nl.pitstop.webapp.models.MaintenanceJob;

/** Model of the maintenance job details page; {@code maintenanceJob} is {@code null} for an unknown job. */
public record WorkshopManagementDetailsViewModel(LocalDateTime date, MaintenanceJob maintenanceJob) {
}
