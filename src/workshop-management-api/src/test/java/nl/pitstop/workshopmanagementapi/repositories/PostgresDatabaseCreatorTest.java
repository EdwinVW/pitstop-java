package nl.pitstop.workshopmanagementapi.repositories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;

import org.junit.jupiter.api.Test;

class PostgresDatabaseCreatorTest {

    private static final String URL = "jdbc:postgresql://localhost:5433/WorkshopManagementEventStore";

    @Test
    void databaseName_ConventionUrl_ReturnsDatabaseName() {
        assertThat(PostgresDatabaseCreator.databaseName(URL)).isEqualTo("WorkshopManagementEventStore");
    }

    @Test
    void databaseName_UrlWithParameters_ReturnsDatabaseName() {
        assertThat(PostgresDatabaseCreator.databaseName("jdbc:postgresql://postgres:5432/Foo?sslmode=disable&ApplicationName=x"))
                .isEqualTo("Foo");
    }

    @Test
    void databaseName_UrlWithoutPort_ReturnsDatabaseName() {
        assertThat(PostgresDatabaseCreator.databaseName("jdbc:postgresql://postgres/Foo")).isEqualTo("Foo");
    }

    @Test
    void databaseName_UrlWithoutDatabase_Throws() {
        assertThatThrownBy(() -> PostgresDatabaseCreator.databaseName("jdbc:postgresql://localhost:5433/"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("jdbc:postgresql://<host>:<port>/<database>");
    }

    @Test
    void databaseName_OtherDatabaseUrl_Throws() {
        assertThatThrownBy(() -> PostgresDatabaseCreator.databaseName(
                "jdbc:mysql://localhost:3306/WorkshopManagementEventStore"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void maintenanceUrl_ConventionUrl_ReplacesOnlyTheDatabase() {
        assertThat(PostgresDatabaseCreator.maintenanceUrl(URL)).isEqualTo("jdbc:postgresql://localhost:5433/postgres");
    }

    @Test
    void maintenanceUrl_UrlWithParameters_KeepsTheParameters() {
        assertThat(PostgresDatabaseCreator.maintenanceUrl("jdbc:postgresql://postgres:5432/WorkshopManagementEventStore?sslmode=disable"))
                .isEqualTo("jdbc:postgresql://postgres:5432/postgres?sslmode=disable");
    }

    @Test
    void quoteIdentifier_Name_IsQuotedWithEmbeddedQuotesDoubled() {
        assertThat(PostgresDatabaseCreator.quoteIdentifier("WorkshopManagementEventStore")).isEqualTo("\"WorkshopManagementEventStore\"");
        assertThat(PostgresDatabaseCreator.quoteIdentifier("a\"b")).isEqualTo("\"a\"\"b\"");
    }

    @Test
    void isConcurrentCreate_DuplicateDatabaseOrUniqueViolation_IsTrue() {
        assertThat(PostgresDatabaseCreator.isConcurrentCreate(new SQLException("exists", "42P04"))).isTrue();
        assertThat(PostgresDatabaseCreator.isConcurrentCreate(new SQLException("unique", "23505"))).isTrue();
    }

    @Test
    void isConcurrentCreate_OtherErrorOrNoSqlState_IsFalse() {
        assertThat(PostgresDatabaseCreator.isConcurrentCreate(new SQLException("no permission", "42501"))).isFalse();
        assertThat(PostgresDatabaseCreator.isConcurrentCreate(new SQLException("no state"))).isFalse();
    }
}
