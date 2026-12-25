package nl.pitstop.workshopmanagementapi.repositories;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import javax.sql.DataSource;

import nl.pitstop.workshopmanagementapi.repositories.model.Customer;
import nl.pitstop.workshopmanagementapi.repositories.model.Vehicle;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Read access to the reference data (customers and vehicles) in the {@code WorkshopManagement} read database, on
 * {@link JdbcClient} (plain SQL). This service only reads
 * that database: the WorkshopManagementEventHandler creates and fills it. Its tables and columns have lowercase
 * names; the unquoted PascalCase names in the SQL below are folded to the same names by PostgreSQL.
 *
 * <p>A missing database (SQLState {@code 3D000}, "database ... does not exist") becomes a
 * {@link DatabaseNotCreatedException}; every other error is rethrown as is.
 *
 * <p>One singleton implements both interfaces. It holds no
 * state besides the {@link JdbcClient}, so it is thread-safe.
 */
public class PostgresRefDataRepository implements VehicleRepository, CustomerRepository {

    /** PostgreSQL SQLState {@code invalid_catalog_name}: connecting to a database that does not exist. */
    static final String DATABASE_NOT_FOUND = "3D000";

    private final JdbcClient jdbcClient;

    /** @param dataSource the (pooled) DataSource for the {@code WorkshopManagement} database */
    public PostgresRefDataRepository(DataSource dataSource) {
        this.jdbcClient = JdbcClient.create(dataSource);
    }

    @Override
    public List<Customer> getCustomers() {
        List<Customer> customers = new ArrayList<>();
        try {
            customers.addAll(jdbcClient.sql("select * from Customer").query(Customer.class).list());
        } catch (RuntimeException ex) {
            throw handleSqlException(ex);
        }
        return customers;
    }

    @Override
    public List<Vehicle> getVehicles() {
        List<Vehicle> vehicles = new ArrayList<>();
        try {
            vehicles.addAll(jdbcClient.sql("select * from Vehicle").query(Vehicle.class).list());
        } catch (RuntimeException ex) {
            throw handleSqlException(ex);
        }
        return vehicles;
    }

    @Override
    public Vehicle getVehicle(String licenseNumber) {
        try {
            // The first row, or null when there is none.
            return jdbcClient.sql("select * from Vehicle where LicenseNumber = :LicenseNumber")
                    .param("LicenseNumber", licenseNumber)
                    .query(Vehicle.class)
                    .list()
                    .stream()
                    .findFirst()
                    .orElse(null);
        } catch (RuntimeException ex) {
            throw handleSqlException(ex);
        }
    }

    @Override
    public Customer getCustomer(String customerId) {
        try {
            // The first row, or null when there is none.
            return jdbcClient.sql("select * from Customer where CustomerId = :CustomerId")
                    .param("CustomerId", customerId)
                    .query(Customer.class)
                    .list()
                    .stream()
                    .findFirst()
                    .orElse(null);
        } catch (RuntimeException ex) {
            throw handleSqlException(ex);
        }
    }

    /**
     * A {@link DatabaseNotCreatedException} when the error is "database not found" ({@code 3D000}), otherwise the
     * original exception.
     *
     * <p>The PostgreSQL error arrives wrapped: in Spring's {@code DataAccessException} (a failing query), or in a Hikari pool exception (a
     * failing connection; Hikari keeps the driver's exception as cause and as "next exception"). So the whole cause
     * chain and each {@link SQLException#getNextException()} chain is searched. The original error is kept as the
     * cause, so the log shows it.
     */
    static RuntimeException handleSqlException(RuntimeException ex) {
        if (isDatabaseNotFound(ex)) {
            return new DatabaseNotCreatedException(
                    "WorkshopManagement database not found. This database is automatically created by the WorkshopManagementEventHandler. Run this service first.",
                    ex);
        }

        // rethrow original exception
        return ex;
    }

    private static boolean isDatabaseNotFound(Throwable ex) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sqlException) {
                for (SQLException error = sqlException; error != null; error = error.getNextException()) {
                    // equals on the constant: getSQLState() can be null.
                    if (DATABASE_NOT_FOUND.equals(error.getSQLState())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
