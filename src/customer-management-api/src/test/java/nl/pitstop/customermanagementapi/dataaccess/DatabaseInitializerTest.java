package nl.pitstop.customermanagementapi.dataaccess;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class DatabaseInitializerTest {

    private static final String URL =
            "jdbc:sqlserver://localhost:1434;databaseName=CustomerManagement;encrypt=true;trustServerCertificate=true";

    @Test
    void databaseName_ConventionUrl_ReturnsDatabaseName() {
        assertThat(DatabaseInitializer.databaseName(URL)).isEqualTo("CustomerManagement");
    }

    @Test
    void databaseName_OtherCaseAndLastProperty_ReturnsDatabaseName() {
        assertThat(DatabaseInitializer.databaseName("jdbc:sqlserver://sqlserver:1433;encrypt=true;DATABASENAME=Foo"))
                .isEqualTo("Foo");
    }

    @Test
    void databaseName_UrlWithoutDatabaseName_Throws() {
        assertThatThrownBy(() -> DatabaseInitializer.databaseName("jdbc:sqlserver://localhost:1434;encrypt=true"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("databaseName");
    }

    @Test
    void masterUrl_ConventionUrl_ReplacesOnlyTheDatabaseName() {
        assertThat(DatabaseInitializer.masterUrl(URL)).isEqualTo(
                "jdbc:sqlserver://localhost:1434;databaseName=master;encrypt=true;trustServerCertificate=true");
    }
}
