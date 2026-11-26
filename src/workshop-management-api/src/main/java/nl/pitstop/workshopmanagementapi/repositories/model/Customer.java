package nl.pitstop.workshopmanagementapi.repositories.model;

/**
 * A customer as replicated into the {@code WorkshopManagement} read database by the EventHandler; returned as
 * is by {@code /api/refdata/customers}.
 */
public record Customer(String customerId, String name, String telephoneNumber) {
}
