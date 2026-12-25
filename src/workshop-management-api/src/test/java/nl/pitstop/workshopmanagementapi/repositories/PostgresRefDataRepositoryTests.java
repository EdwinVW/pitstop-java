package nl.pitstop.workshopmanagementapi.repositories;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.BadSqlGrammarException;

/**
 * Tests for the "database not found" mapping of {@link PostgresRefDataRepository}, with the exception shapes the
 * JDBC driver, Spring and Hikari produce.
 */
class PostgresRefDataRepositoryTests {

    private static final String DATABASE_NOT_FOUND_MESSAGE =
            "WorkshopManagement database not found. This database is automatically created by the WorkshopManagementEventHandler. Run this service first.";

    @Test
    void handleSqlException_SqlState3D000_In_A_Spring_DataAccessException_Becomes_DatabaseNotCreatedException() {
        RuntimeException ex = new DataAccessResourceFailureException("Failed to obtain JDBC Connection",
                postgresError("3D000"));

        RuntimeException result = PostgresRefDataRepository.handleSqlException(ex);

        assertThat(result).isInstanceOf(DatabaseNotCreatedException.class).hasMessage(DATABASE_NOT_FOUND_MESSAGE)
                .hasCause(ex);
    }

    @Test
    void handleSqlException_SqlState3D000_As_Next_Exception_Of_A_Pool_Timeout_Becomes_DatabaseNotCreatedException() {
        // Hikari: "Connection is not available, request timed out", with the driver's error as next exception.
        // The timeout itself has no SQLState here, which must not break the search.
        SQLTransientConnectionException timeout = new SQLTransientConnectionException("request timed out");
        timeout.setNextException(postgresError("3D000"));
        RuntimeException ex = new DataAccessResourceFailureException("Failed to obtain JDBC Connection", timeout);

        RuntimeException result = PostgresRefDataRepository.handleSqlException(ex);

        assertThat(result).isInstanceOf(DatabaseNotCreatedException.class).hasMessage(DATABASE_NOT_FOUND_MESSAGE);
    }

    @Test
    void handleSqlException_SqlState3D000_As_Cause_Of_A_Non_Spring_Exception_Becomes_DatabaseNotCreatedException() {
        // Hikari's PoolInitializationException (first connection of the pool) is a plain RuntimeException.
        RuntimeException ex = new RuntimeException("Failed to initialize pool", postgresError("3D000"));

        assertThat(PostgresRefDataRepository.handleSqlException(ex)).isInstanceOf(DatabaseNotCreatedException.class);
    }

    @Test
    void handleSqlException_Other_Error_Returns_The_Original_Exception() {
        // 42P01 = undefined_table
        RuntimeException ex = new BadSqlGrammarException("query", "select * from Customer", postgresError("42P01"));

        assertThat(PostgresRefDataRepository.handleSqlException(ex)).isSameAs(ex);
    }

    private static SQLException postgresError(String sqlState) {
        return new SQLException("PostgreSQL error " + sqlState, sqlState);
    }
}
