package nl.pitstop.workshopmanagementeventhandler.dataaccess;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class DbInitializerTest {

    private static final String URL =
            "jdbc:sqlserver://sqlserver:1433;databaseName=WorkshopManagement;encrypt=true;trustServerCertificate=true";

    @Test
    void databaseName_IsReadFromTheJdbcUrl() {
        assertThat(DbInitializer.databaseName(URL)).isEqualTo("WorkshopManagement");
    }

    @Test
    void masterUrl_ReplacesOnlyTheDatabaseName() {
        assertThat(DbInitializer.masterUrl(URL)).isEqualTo(
                "jdbc:sqlserver://sqlserver:1433;databaseName=master;encrypt=true;trustServerCertificate=true");
    }

    @Test
    void masterUrl_DatabaseNameAtTheEnd() {
        assertThat(DbInitializer.masterUrl("jdbc:sqlserver://localhost:1434;databaseName=WorkshopManagement"))
                .isEqualTo("jdbc:sqlserver://localhost:1434;databaseName=master");
    }

    @Test
    void urlWithoutDatabaseName_Throws() {
        assertThatThrownBy(() -> DbInitializer.masterUrl("jdbc:sqlserver://localhost:1434;encrypt=true"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("databaseName");
    }
}
