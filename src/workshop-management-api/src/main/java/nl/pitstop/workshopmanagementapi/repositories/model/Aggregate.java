package nl.pitstop.workshopmanagementapi.repositories.model;

/**
 * A row of the event-store table {@code WorkshopPlanning}: the aggregate and its current version.
 *
 * @param id             the aggregate id (the planning date, {@code yyyy-MM-dd})
 * @param currentVersion the version of the last stored event
 */
public record Aggregate(String id, int currentVersion) {
}
