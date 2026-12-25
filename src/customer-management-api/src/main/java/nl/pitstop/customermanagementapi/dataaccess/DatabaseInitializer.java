package nl.pitstop.customermanagementapi.dataaccess;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import nl.pitstop.infrastructure.messaging.Retry;
import org.flywaydb.core.Flyway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.stereotype.Component;

/**
 * Creates and migrates the database at startup, with retry.
 *
 * <p>Flyway does not create a missing database, and PostgreSQL has no {@code CREATE DATABASE IF NOT EXISTS}.
 * So before migrating, this strategy connects to the {@code postgres} maintenance database (derived from
 * {@code spring.datasource.url}), checks {@code pg_database} and creates the database when it does not exist.
 * Both steps run inside one retry (1 attempt + 10 retries, 10 seconds apart), which also covers PostgreSQL
 * still starting up.
 *
 * <p>Spring Boot runs this before the JPA {@code EntityManagerFactory} is created, so
 * {@code ddl-auto=validate} checks the entity mapping against the migrated schema.
 */
@Component
public class DatabaseInitializer implements FlywayMigrationStrategy {

    private static final Logger log = LoggerFactory.getLogger(DatabaseInitializer.class);

    private static final int INIT_RETRIES = 10;
    private static final Duration INIT_RETRY_DELAY = Duration.ofSeconds(10);

    /** The database every PostgreSQL server has; used to create the service's own database. */
    static final String MAINTENANCE_DATABASE = "postgres";

    // The JDBC URL format: jdbc:postgresql://<host>[:<port>]/<database>[?<parameters>].
    // Groups: 1 = everything up to the database, 2 = the database, 3 = the optional parameters.
    private static final Pattern URL_FORMAT = Pattern.compile("^(jdbc:postgresql://[^/?]+/)([^/?]+)(\\?.*)?$");

    // A CREATE DATABASE that fails because another instance created the same database between the
    // pg_database check and the create: duplicate_database, or a unique violation on pg_database when both
    // creates run at the same moment.
    private static final Set<String> CONCURRENT_CREATE_SQL_STATES = Set.of("42P04", "23505");

    private final String url;
    private final String username;
    private final String password;

    public DatabaseInitializer(
            @Value("${spring.datasource.url}") String url,
            @Value("${spring.datasource.username}") String username,
            @Value("${spring.datasource.password}") String password) {
        this.url = url;
        this.username = username;
        this.password = password;
    }

    @Override
    public void migrate(Flyway flyway) {
        String databaseName = databaseName(url);
        Retry.run(INIT_RETRIES, INIT_RETRY_DELAY, "initializing database " + databaseName, () -> {
            createDatabaseIfNotExists(databaseName);
            flyway.migrate();
        });
    }

    private void createDatabaseIfNotExists(String databaseName) throws SQLException {
        // A plain JDBC connection instead of the pooled DataSource: the pool points at the database that may
        // not exist yet, and this one-off connection to the maintenance database is closed right away.
        // It is in auto-commit mode, which CREATE DATABASE requires (it can't run inside a transaction).
        try (Connection connection = DriverManager.getConnection(maintenanceUrl(url), username, password)) {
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
                    "spring.datasource.url must have the format 'jdbc:postgresql://<host>:<port>/<database>', but is: "
                            + jdbcUrl);
        }
        return matcher;
    }
}
