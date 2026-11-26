package nl.pitstop.customermanagementapi.dataaccess;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Duration;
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
 * <p>Flyway does not create a missing database. So before migrating, this strategy
 * connects to {@code master} (derived from {@code spring.datasource.url}) and creates the database when
 * it does not exist. Both steps run inside one retry (1 attempt + 10 retries, 10 seconds
 * apart), which also covers SQL Server still starting up.
 *
 * <p>Spring Boot runs this before the JPA {@code EntityManagerFactory} is created, so
 * {@code ddl-auto=validate} checks the entity mapping against the migrated schema.
 */
@Component
public class DatabaseInitializer implements FlywayMigrationStrategy {

    private static final Logger log = LoggerFactory.getLogger(DatabaseInitializer.class);

    private static final int INIT_RETRIES = 10;
    private static final Duration INIT_RETRY_DELAY = Duration.ofSeconds(10);

    // The JDBC URL format: jdbc:sqlserver://<host>:<port>;databaseName=<db>;...
    // (SQL Server driver property names are case-insensitive.)
    private static final Pattern DATABASE_NAME = Pattern.compile("(?i)(;\\s*databaseName\\s*=\\s*)([^;]+)");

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

    private void createDatabaseIfNotExists(String databaseName) throws Exception {
        // A plain JDBC connection instead of the pooled DataSource: the pool points at the database
        // that may not exist yet, and this one-off connection to master is closed right away.
        try (Connection connection = DriverManager.getConnection(masterUrl(url), username, password)) {
            if (databaseExists(connection, databaseName)) {
                return;
            }
            // CREATE DATABASE cannot take a parameter, so the name is quoted as an identifier.
            try (Statement statement = connection.createStatement()) {
                statement.execute("CREATE DATABASE [" + databaseName.replace("]", "]]") + "]");
            }
            log.info("Created database {}", databaseName);
        }
    }

    private static boolean databaseExists(Connection connection, String databaseName) throws Exception {
        try (PreparedStatement query = connection.prepareStatement("SELECT DB_ID(?)")) {
            query.setString(1, databaseName);
            try (ResultSet result = query.executeQuery()) {
                return result.next() && result.getObject(1) != null;
            }
        }
    }

    /** The database name from a SQL Server JDBC URL ({@code ;databaseName=<db>}). */
    static String databaseName(String jdbcUrl) {
        Matcher matcher = DATABASE_NAME.matcher(jdbcUrl);
        if (!matcher.find()) {
            throw new IllegalStateException(
                    "spring.datasource.url must contain ';databaseName=<name>', but is: " + jdbcUrl);
        }
        return matcher.group(2).trim();
    }

    /** The same JDBC URL, pointing at the {@code master} database. */
    static String masterUrl(String jdbcUrl) {
        databaseName(jdbcUrl); // validates the URL
        return DATABASE_NAME.matcher(jdbcUrl).replaceFirst("$1master");
    }
}
