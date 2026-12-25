package nl.pitstop.workshopmanagementeventhandler.dataaccess;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;

import org.junit.jupiter.api.Test;

class DbInitializerTest {

    private static final String URL = "jdbc:postgresql://localhost:5433/WorkshopManagement";

    @Test
    void databaseName_ConventionUrl_ReturnsDatabaseName() {
        assertThat(DbInitializer.databaseName(URL)).isEqualTo("WorkshopManagement");
    }

    @Test
    void databaseName_UrlWithParameters_ReturnsDatabaseName() {
        assertThat(DbInitializer.databaseName("jdbc:postgresql://postgres:5432/Foo?sslmode=disable&ApplicationName=x"))
                .isEqualTo("Foo");
    }

    @Test
    void databaseName_UrlWithoutPort_ReturnsDatabaseName() {
        assertThat(DbInitializer.databaseName("jdbc:postgresql://postgres/Foo")).isEqualTo("Foo");
    }

    @Test
    void databaseName_UrlWithoutDatabase_Throws() {
        assertThatThrownBy(() -> DbInitializer.databaseName("jdbc:postgresql://localhost:5433/"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("jdbc:postgresql://<host>:<port>/<database>");
    }

    @Test
    void databaseName_OtherDatabaseUrl_Throws() {
        assertThatThrownBy(() -> DbInitializer.databaseName(
                "jdbc:mysql://localhost:3306/WorkshopManagement"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void maintenanceUrl_ConventionUrl_ReplacesOnlyTheDatabase() {
        assertThat(DbInitializer.maintenanceUrl(URL)).isEqualTo("jdbc:postgresql://localhost:5433/postgres");
    }

    @Test
    void maintenanceUrl_UrlWithParameters_KeepsTheParameters() {
        assertThat(DbInitializer.maintenanceUrl("jdbc:postgresql://postgres:5432/WorkshopManagement?sslmode=disable"))
                .isEqualTo("jdbc:postgresql://postgres:5432/postgres?sslmode=disable");
    }

    @Test
    void quoteIdentifier_Name_IsQuotedWithEmbeddedQuotesDoubled() {
        assertThat(DbInitializer.quoteIdentifier("WorkshopManagement")).isEqualTo("\"WorkshopManagement\"");
        assertThat(DbInitializer.quoteIdentifier("a\"b")).isEqualTo("\"a\"\"b\"");
    }

    @Test
    void isConcurrentCreate_DuplicateDatabaseOrUniqueViolation_IsTrue() {
        assertThat(DbInitializer.isConcurrentCreate(new SQLException("exists", "42P04"))).isTrue();
        assertThat(DbInitializer.isConcurrentCreate(new SQLException("unique", "23505"))).isTrue();
    }

    @Test
    void isConcurrentCreate_OtherError_IsFalse() {
        assertThat(DbInitializer.isConcurrentCreate(new SQLException("no permission", "42501"))).isFalse();
        assertThat(DbInitializer.isConcurrentCreate(new SQLException("no state"))).isFalse();
    }
}
