package nl.pitstop.customermanagementapi.dataaccess;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;

import org.junit.jupiter.api.Test;

class DatabaseInitializerTest {

    private static final String URL = "jdbc:postgresql://localhost:5433/CustomerManagement";

    @Test
    void databaseName_ConventionUrl_ReturnsDatabaseName() {
        assertThat(DatabaseInitializer.databaseName(URL)).isEqualTo("CustomerManagement");
    }

    @Test
    void databaseName_UrlWithParameters_ReturnsDatabaseName() {
        assertThat(DatabaseInitializer.databaseName("jdbc:postgresql://postgres:5432/Foo?sslmode=disable&ApplicationName=x"))
                .isEqualTo("Foo");
    }

    @Test
    void databaseName_UrlWithoutPort_ReturnsDatabaseName() {
        assertThat(DatabaseInitializer.databaseName("jdbc:postgresql://postgres/Foo")).isEqualTo("Foo");
    }

    @Test
    void databaseName_UrlWithoutDatabase_Throws() {
        assertThatThrownBy(() -> DatabaseInitializer.databaseName("jdbc:postgresql://localhost:5433/"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("jdbc:postgresql://<host>:<port>/<database>");
    }

    @Test
    void databaseName_OtherDatabaseUrl_Throws() {
        assertThatThrownBy(() -> DatabaseInitializer.databaseName(
                "jdbc:mysql://localhost:3306/CustomerManagement"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void maintenanceUrl_ConventionUrl_ReplacesOnlyTheDatabase() {
        assertThat(DatabaseInitializer.maintenanceUrl(URL)).isEqualTo("jdbc:postgresql://localhost:5433/postgres");
    }

    @Test
    void maintenanceUrl_UrlWithParameters_KeepsTheParameters() {
        assertThat(DatabaseInitializer.maintenanceUrl("jdbc:postgresql://postgres:5432/CustomerManagement?sslmode=disable"))
                .isEqualTo("jdbc:postgresql://postgres:5432/postgres?sslmode=disable");
    }

    @Test
    void quoteIdentifier_Name_IsQuotedWithEmbeddedQuotesDoubled() {
        assertThat(DatabaseInitializer.quoteIdentifier("CustomerManagement")).isEqualTo("\"CustomerManagement\"");
        assertThat(DatabaseInitializer.quoteIdentifier("a\"b")).isEqualTo("\"a\"\"b\"");
    }

    @Test
    void isConcurrentCreate_DuplicateDatabaseOrUniqueViolation_IsTrue() {
        assertThat(DatabaseInitializer.isConcurrentCreate(new SQLException("exists", "42P04"))).isTrue();
        assertThat(DatabaseInitializer.isConcurrentCreate(new SQLException("unique", "23505"))).isTrue();
    }

    @Test
    void isConcurrentCreate_OtherError_IsFalse() {
        assertThat(DatabaseInitializer.isConcurrentCreate(new SQLException("no permission", "42501"))).isFalse();
        assertThat(DatabaseInitializer.isConcurrentCreate(new SQLException("no state"))).isFalse();
    }
}
