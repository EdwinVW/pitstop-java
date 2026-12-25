package nl.pitstop.workshopmanagementapi.repositories;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Creates the service's PostgreSQL database when it does not exist yet.
 *
 * <p>PostgreSQL has no {@code CREATE DATABASE IF NOT EXISTS}, and a connection to a database that does not exist
 * fails. So this class connects to the {@code postgres} maintenance database (derived from the service's JDBC URL),
 * checks {@code pg_database} and creates the database when needed. The caller retries on failure (PostgreSQL may
 * still be starting) and creates the tables afterwards.
 *
 * <p>Each service owns its own copy of this class (database-per-service); the copies have the same shape.
 */
public final class PostgresDatabaseCreator {

    private static final Logger log = LoggerFactory.getLogger(PostgresDatabaseCreator.class);

    /** The database every PostgreSQL server has; used to create the service's own database. */
    static final String MAINTENANCE_DATABASE = "postgres";

    // The JDBC URL format: jdbc:postgresql://<host>[:<port>]/<database>[?<parameters>].
    // Groups: 1 = everything up to the database, 2 = the database, 3 = the optional parameters.
    private static final Pattern URL_FORMAT = Pattern.compile("^(jdbc:postgresql://[^/?]+/)([^/?]+)(\\?.*)?$");

    // A CREATE DATABASE that fails because another instance created the same database between the
    // pg_database check and the create: duplicate_database, or a unique violation on pg_database when both
    // creates run at the same moment.
    private static final Set<String> CONCURRENT_CREATE_SQL_STATES = Set.of("42P04", "23505");

    private PostgresDatabaseCreator() {
    }

    /**
     * Creates the database named in {@code jdbcUrl} when it does not exist yet.
     *
     * @param jdbcUrl  the JDBC URL of the service's database ({@code jdbc:postgresql://host:port/<db>})
     * @param username PostgreSQL user name
     * @param password PostgreSQL password
     */
    public static void createIfNotExists(String jdbcUrl, String username, String password) throws SQLException {
        String databaseName = databaseName(jdbcUrl);
        // A plain JDBC connection instead of the pooled DataSource: the pool points at the database that may
        // not exist yet, and this one-off connection to the maintenance database is closed right away.
        // It is in auto-commit mode, which CREATE DATABASE requires (it can't run inside a transaction).
        try (Connection connection = DriverManager.getConnection(maintenanceUrl(jdbcUrl), username, password)) {
            if (databaseExists(connection, databaseName)) {
                return;
            }
            try (Statement statement = connection.createStatement()) {
                statement.execute("CREATE DATABASE " + quoteIdentifier(databaseName));
                log.info("Created database {}", databaseName);
            } catch (SQLException ex) {
                if (!isConcurrentCreate(ex)) {
                    throw ex;
                }
                log.info("Database {} was created by another instance", databaseName);
            }
        }
    }

    private static boolean databaseExists(Connection connection, String databaseName) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("select 1 from pg_database where datname = ?")) {
            query.setString(1, databaseName);
            try (ResultSet result = query.executeQuery()) {
                return result.next();
            }
        }
    }

    /** The database name from a PostgreSQL JDBC URL ({@code jdbc:postgresql://host:port/<db>?...}). */
    static String databaseName(String jdbcUrl) {
        return parse(jdbcUrl).group(2);
    }

    /** The same JDBC URL, incl. its parameters, pointing at the {@code postgres} maintenance database. */
    static String maintenanceUrl(String jdbcUrl) {
        Matcher matcher = parse(jdbcUrl);
        String parameters = matcher.group(3) == null ? "" : matcher.group(3);
        return matcher.group(1) + MAINTENANCE_DATABASE + parameters;
    }

    /**
     * The database name as a quoted identifier. CREATE DATABASE can't take a parameter, so the name is quoted
     * (embedded quotes doubled). Quoting also keeps its PascalCase: the JDBC URL refers to the database by its
     * exact name, while an unquoted name would be folded to lowercase.
     */
    static String quoteIdentifier(String name) {
        return "\"" + name.replace("\"", "\"\"") + "\"";
    }

    /** Whether a failed CREATE DATABASE means that another instance created the database first. */
    static boolean isConcurrentCreate(SQLException ex) {
        // The null check is needed: an exception can have no SQLState, and Set.of(...).contains(null) throws.
        String sqlState = ex.getSQLState();
        return sqlState != null && CONCURRENT_CREATE_SQL_STATES.contains(sqlState);
    }

    private static Matcher parse(String jdbcUrl) {
        Matcher matcher = URL_FORMAT.matcher(jdbcUrl);
        if (!matcher.matches()) {
            throw new IllegalStateException(
                    "The JDBC URL must have the format 'jdbc:postgresql://<host>:<port>/<database>', but is: "
                            + jdbcUrl);
        }
        return matcher;
    }
}
