package nl.pitstop.uitest;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

/**
 * Clears all Pitstop databases before each test to ensure a clean state.
 * SQL statements match {@code scripts/clear-databases.sql} (pinned by {@code DatabaseCleanerTest}).
 */
public final class DatabaseCleaner {

    // Delete order is important: child rows before parent rows to avoid FK violations.
    static final List<String> DELETE_STATEMENTS = List.of(
            "IF DB_ID('CustomerManagement') IS NOT NULL delete from CustomerManagement.dbo.Customer",

            "IF DB_ID('Invoicing') IS NOT NULL delete from Invoicing.dbo.Invoice",
            "IF DB_ID('Invoicing') IS NOT NULL delete from Invoicing.dbo.Customer",
            "IF DB_ID('Invoicing') IS NOT NULL delete from Invoicing.dbo.MaintenanceJob",

            "IF DB_ID('Notification') IS NOT NULL delete from Notification.dbo.Customer",
            "IF DB_ID('Notification') IS NOT NULL delete from Notification.dbo.MaintenanceJob",

            "IF DB_ID('VehicleManagement') IS NOT NULL delete from VehicleManagement.dbo.Vehicle",

            "IF DB_ID('WorkshopManagement') IS NOT NULL delete from WorkshopManagement.dbo.MaintenanceJob",
            "IF DB_ID('WorkshopManagement') IS NOT NULL delete from WorkshopManagement.dbo.Vehicle",
            "IF DB_ID('WorkshopManagement') IS NOT NULL delete from WorkshopManagement.dbo.Customer",

            "IF DB_ID('WorkshopManagementEventStore') IS NOT NULL delete from WorkshopManagementEventStore.dbo.WorkshopPlanningEvent",
            "IF DB_ID('WorkshopManagementEventStore') IS NOT NULL delete from WorkshopManagementEventStore.dbo.WorkshopPlanning");

    private DatabaseCleaner() {
    }

    public static void clearAll() throws SQLException, InterruptedException {
        try (Connection connection = DriverManager.getConnection(
                TestConstants.SQL_URL, TestConstants.SQL_USERNAME, TestConstants.SQL_PASSWORD)) {
            for (String sql : DELETE_STATEMENTS) {
                try (Statement statement = connection.createStatement()) {
                    // execute, not executeUpdate: when the IF is false the batch returns no update count at all.
                    statement.execute(sql);
                }
            }
        }

        // Allow time for the database cleanup to fully complete before starting the test.
        Thread.sleep(TestConstants.DATABASE_CLEANUP_DELAY);
    }
}
