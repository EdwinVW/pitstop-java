package nl.pitstop.uitest;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Clears all Pitstop databases before each test to ensure a clean state.
 *
 * <p>PostgreSQL has no cross-database queries, so the cleaner checks on the maintenance database
 * ({@link TestConstants#SQL_URL}) which Pitstop databases exist, and opens one connection per existing database to
 * empty its tables. A database that doesn't exist yet (its service has never started) is skipped. The tables are
 * emptied, not dropped, so the schema and Flyway's history stay.
 */
public final class DatabaseCleaner {

    /**
     * Per database the tables to empty, in delete order: child rows before parent rows to avoid FK violations.
     * The names are unquoted, so PostgreSQL folds them to the lowercase table names.
     */
    static final Map<String, List<String>> TABLES_PER_DATABASE = createTablesPerDatabase();

    // The JDBC URL format: jdbc:postgresql://<host>[:<port>]/<database>[?<parameters>].
    // Groups: 1 = everything up to the database, 2 = the database, 3 = the optional parameters.
    private static final Pattern URL_FORMAT = Pattern.compile("^(jdbc:postgresql://[^/?]+/)([^/?]+)(\\?.*)?$");

    private DatabaseCleaner() {
    }

    public static void clearAll() throws SQLException, InterruptedException {
        try (Connection maintenance = connect(TestConstants.SQL_URL)) {
            for (Map.Entry<String, List<String>> database : TABLES_PER_DATABASE.entrySet()) {
                if (databaseExists(maintenance, database.getKey())) {
                    clearDatabase(database.getKey(), database.getValue());
                }
            }
        }

        // Allow time for the database cleanup to fully complete before starting the test.
        Thread.sleep(TestConstants.DATABASE_CLEANUP_DELAY);
    }

    private static void clearDatabase(String databaseName, List<String> tables) throws SQLException {
        try (Connection connection = connect(databaseUrl(TestConstants.SQL_URL, databaseName));
                Statement statement = connection.createStatement()) {
            for (String sql : deleteStatements(tables)) {
                statement.executeUpdate(sql);
            }
        }
    }

    private static boolean databaseExists(Connection maintenance, String databaseName) throws SQLException {
        try (PreparedStatement query = maintenance.prepareStatement("select 1 from pg_database where datname = ?")) {
            query.setString(1, databaseName);
            try (ResultSet result = query.executeQuery()) {
                return result.next();
            }
        }
    }

    private static Connection connect(String url) throws SQLException {
        return DriverManager.getConnection(url, TestConstants.SQL_USERNAME, TestConstants.SQL_PASSWORD);
    }

    /** The {@code delete from} statements for the tables, in the given order. */
    static List<String> deleteStatements(List<String> tables) {
        return tables.stream().map(table -> "delete from " + table).toList();
    }

    /** The same JDBC URL, incl. its parameters, pointing at another database. */
    static String databaseUrl(String jdbcUrl, String databaseName) {
        Matcher matcher = URL_FORMAT.matcher(jdbcUrl);
        if (!matcher.matches()) {
            throw new IllegalStateException(
                    "The JDBC URL must have the format 'jdbc:postgresql://<host>:<port>/<database>', but is: "
                            + jdbcUrl);
        }
        String parameters = matcher.group(3) == null ? "" : matcher.group(3);
        return matcher.group(1) + databaseName + parameters;
    }

    private static Map<String, List<String>> createTablesPerDatabase() {
        // A LinkedHashMap keeps the order, so the databases are always cleaned in the same order.
        Map<String, List<String>> tables = new LinkedHashMap<>();
        tables.put("CustomerManagement", List.of("Customer"));
        tables.put("Invoicing", List.of("Invoice", "Customer", "MaintenanceJob"));
        tables.put("Notification", List.of("Customer", "MaintenanceJob"));
        tables.put("VehicleManagement", List.of("Vehicle"));
        tables.put("WorkshopManagement", List.of("MaintenanceJob", "Vehicle", "Customer"));
        tables.put("WorkshopManagementEventStore", List.of("WorkshopPlanningEvent", "WorkshopPlanning"));
        return tables;
    }
}
