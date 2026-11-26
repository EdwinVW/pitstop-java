package nl.pitstop.workshopmanagementapi.repositories;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.BadSqlGrammarException;

/**
 * Tests for the "database not found" mapping of {@link SqlServerRefDataRepository}, with the exception shapes the
 * JDBC driver, Spring and Hikari produce.
 */
class SqlServerRefDataRepositoryTests {

    private static final String DATABASE_NOT_FOUND_MESSAGE =
            "WorkshopManagement database not found. This database is automatically created by the WorkshopManagementEventHandler. Run this service first.";

    @Test
    void handleSqlException_Error4060_In_A_Spring_DataAccessException_Becomes_DatabaseNotCreatedException() {
        RuntimeException ex = new DataAccessResourceFailureException("Failed to obtain JDBC Connection",
                sqlServerError(4060));

        RuntimeException result = SqlServerRefDataRepository.handleSqlException(ex);

        assertThat(result).isInstanceOf(DatabaseNotCreatedException.class).hasMessage(DATABASE_NOT_FOUND_MESSAGE)
                .hasCause(ex);
    }

    @Test
    void handleSqlException_Error4060_As_Next_Exception_Of_A_Pool_Timeout_Becomes_DatabaseNotCreatedException() {
        // Hikari: "Connection is not available, request timed out", with the driver's error as next exception.
        SQLTransientConnectionException timeout = new SQLTransientConnectionException("request timed out");
        timeout.setNextException(sqlServerError(4060));
        RuntimeException ex = new DataAccessResourceFailureException("Failed to obtain JDBC Connection", timeout);

        RuntimeException result = SqlServerRefDataRepository.handleSqlException(ex);

        assertThat(result).isInstanceOf(DatabaseNotCreatedException.class).hasMessage(DATABASE_NOT_FOUND_MESSAGE);
    }

    @Test
    void handleSqlException_Error4060_As_Cause_Of_A_Non_Spring_Exception_Becomes_DatabaseNotCreatedException() {
        // Hikari's PoolInitializationException (first connection of the pool) is a plain RuntimeException.
        RuntimeException ex = new RuntimeException("Failed to initialize pool", sqlServerError(4060));

        assertThat(SqlServerRefDataRepository.handleSqlException(ex)).isInstanceOf(DatabaseNotCreatedException.class);
    }

    @Test
    void handleSqlException_Other_Error_Returns_The_Original_Exception() {
        RuntimeException ex = new BadSqlGrammarException("query", "select * from Customer", sqlServerError(208));

        assertThat(SqlServerRefDataRepository.handleSqlException(ex)).isSameAs(ex);
    }

    private static SQLException sqlServerError(int errorCode) {
        return new SQLException("SQL Server error " + errorCode, "S0001", errorCode);
    }
}
