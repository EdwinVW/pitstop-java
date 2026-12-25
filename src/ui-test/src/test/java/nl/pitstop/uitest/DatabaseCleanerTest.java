package nl.pitstop.uitest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Offline guard for the parts of the {@link DatabaseCleaner} that need no database. */
class DatabaseCleanerTest {

    @Test
    void tablesPerDatabase_CoverAllPitstopDatabases() {
        assertThat(DatabaseCleaner.TABLES_PER_DATABASE).containsOnlyKeys(
                "CustomerManagement", "Invoicing", "Notification", "VehicleManagement", "WorkshopManagement",
                "WorkshopManagementEventStore");
    }

    @Test
    void tablesPerDatabase_ChildTablesBeforeTheirParents() {
        // The only foreign keys: MaintenanceJob → Customer/Vehicle (read model), WorkshopPlanningEvent → WorkshopPlanning.
        assertThat(DatabaseCleaner.TABLES_PER_DATABASE.get("WorkshopManagement"))
                .containsExactly("MaintenanceJob", "Vehicle", "Customer");
        assertThat(DatabaseCleaner.TABLES_PER_DATABASE.get("WorkshopManagementEventStore"))
                .containsExactly("WorkshopPlanningEvent", "WorkshopPlanning");
    }

    @Test
    void deleteStatements_OnePerTable_InOrder() {
        assertThat(DatabaseCleaner.deleteStatements(List.of("Invoice", "Customer")))
                .containsExactly("delete from Invoice", "delete from Customer");
    }

    @Test
    void databaseUrl_MaintenanceUrl_PointsAtTheDatabase() {
        assertThat(DatabaseCleaner.databaseUrl("jdbc:postgresql://localhost:5433/postgres", "Invoicing"))
                .isEqualTo("jdbc:postgresql://localhost:5433/Invoicing");
    }

    @Test
    void databaseUrl_UrlWithParameters_KeepsTheParameters() {
        assertThat(DatabaseCleaner.databaseUrl("jdbc:postgresql://localhost:5433/postgres?sslmode=disable", "Invoicing"))
                .isEqualTo("jdbc:postgresql://localhost:5433/Invoicing?sslmode=disable");
    }

    @Test
    void databaseUrl_OtherDatabaseUrl_Throws() {
        assertThatThrownBy(() -> DatabaseCleaner.databaseUrl("jdbc:mysql://localhost:3306/postgres", "Invoicing"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("jdbc:postgresql://<host>:<port>/<database>");
    }
}
