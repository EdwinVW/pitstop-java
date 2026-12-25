package nl.pitstop.workshopmanagementeventhandler.dataaccess;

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
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.stereotype.Component;

/**
 * Makes sure the WorkshopManagement database exists and is migrated before JPA starts, with retry.
 *
 * <p>Spring Boot calls this strategy instead of {@code flyway.migrate()} at startup, before the JPA
 * {@code EntityManagerFactory} is created (so {@code ddl-auto=validate} sees the migrated schema).
 * Flyway does not create a missing database, and PostgreSQL has no {@code CREATE DATABASE IF NOT EXISTS}.
 * So this class first connects to the {@code postgres} maintenance database, checks {@code pg_database}
 * and creates the database when needed. It runs exactly once, at startup.
 */
@Component
public class DbInitializer implements FlywayMigrationStrategy {

    private static final Logger log = LoggerFactory.getLogger(DbInitializer.class);

    // 5 retries, 5 seconds apart, around the whole initialization. Retry.run takes the number of
    // retries, so this makes at most 6 attempts.
    private static final int RETRIES = 5;
    private static final Duration RETRY_DELAY = Duration.ofSeconds(5);

    /** The database every PostgreSQL server has; used to create the service's own database. */
    static final String MAINTENANCE_DATABASE = "postgres";

    // The JDBC URL format: jdbc:postgresql://<host>[:<port>]/<database>[?<parameters>].
    // Groups: 1 = everything up to the database, 2 = the database, 3 = the optional parameters.
    private static final Pattern URL_FORMAT = Pattern.compile("^(jdbc:postgresql://[^/?]+/)([^/?]+)(\\?.*)?$");

    // A CREATE DATABASE that fails because another instance created the same database between the
    // pg_database check and the create: duplicate_database, or a unique violation on pg_database when both
    // creates run at the same moment.
    private static final Set<String> CONCURRENT_CREATE_SQL_STATES = Set.of("42P04", "23505");

    private final DataSourceProperties dataSourceProperties;

    public DbInitializer(DataSourceProperties dataSourceProperties) {
        this.dataSourceProperties = dataSourceProperties;
    }

    @Override
    public void migrate(Flyway flyway) {
        String databaseName = databaseName(dataSourceProperties.getUrl());
        log.info("Ensure {} Database", databaseName);

        // "connecting to DB" makes Retry log "Error connecting to DB. Retrying in 5 sec.".
        Retry.run(RETRIES, RETRY_DELAY, "connecting to DB", () -> {
            createDatabaseIfNotExists(databaseName);
            flyway.migrate();
        });

        log.info("{} Database available", databaseName);
    }

    private void createDatabaseIfNotExists(String databaseName) throws SQLException {
        // A plain JDBC connection in auto-commit mode, which CREATE DATABASE requires (it can't run inside a
        // transaction). The pool points at the database that may not exist yet.
        String maintenanceUrl = maintenanceUrl(dataSourceProperties.getUrl());
        try (Connection connection = DriverManager.getConnection(
                maintenanceUrl, dataSourceProperties.getUsername(), dataSourceProperties.getPassword())) {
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
