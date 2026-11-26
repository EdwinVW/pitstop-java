package nl.pitstop.webapp.models;

import java.time.LocalDateTime;
import java.util.List;

/** The planning of one workshop day, as returned by {@code GET /api/workshopplanning/{planningDate}}. */
public class WorkshopPlanning {

    private LocalDateTime date;
    private List<MaintenanceJob> jobs;

    public LocalDateTime getDate() {
        return date;
    }

    public void setDate(LocalDateTime date) {
        this.date = date;
    }

    public List<MaintenanceJob> getJobs() {
        return jobs;
    }

    public void setJobs(List<MaintenanceJob> jobs) {
        this.jobs = jobs;
    }
}
