package nl.pitstop.workshopmanagementapi.events;

/**
 * The customer of a maintenance job, as sent in {@link MaintenanceJobPlanned} and the
 * {@code PlanMaintenanceJob} command: a named nested object on the wire ({@code customerInfo}).
 *
 * @param id the customer id
 */
public record CustomerInfo(String id, String name, String telephoneNumber) {
}
