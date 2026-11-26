package nl.pitstop.workshopmanagementeventhandler.dataaccess;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.Duration;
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
 * Flyway does not create a missing database, so this class first creates it on {@code master}. It runs
 * exactly once, at startup.
 */
@Component
public class DbInitializer implements FlywayMigrationStrategy {

    private static final Logger log = LoggerFactory.getLogger(DbInitializer.class);

    // 5 retries, 5 seconds apart, around the whole initialization. Retry.run takes the number of
    // retries, so this makes at most 6 attempts.
    private static final int RETRIES = 5;
    private static final Duration RETRY_DELAY = Duration.ofSeconds(5);

    private static final Pattern DATABASE_NAME = Pattern.compile("(?i)(databaseName=)([^;]+)");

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

    private void createDatabaseIfNotExists(String databaseName) throws Exception {
        String masterUrl = masterUrl(dataSourceProperties.getUrl());
        try (Connection connection = DriverManager.getConnection(
                masterUrl, dataSourceProperties.getUsername(), dataSourceProperties.getPassword());
                Statement statement = connection.createStatement()) {
            // CREATE DATABASE does not accept parameters. The name comes from our own configuration,
            // and is quoted as an identifier anyway.
            String quotedName = "[" + databaseName.replace("]", "]]") + "]";
            statement.execute("IF DB_ID(N'" + databaseName.replace("'", "''") + "') IS NULL "
                    + "CREATE DATABASE " + quotedName);
        }
    }

    /** The {@code databaseName} property of a SQL Server JDBC URL. */
    static String databaseName(String jdbcUrl) {
        Matcher matcher = DATABASE_NAME.matcher(jdbcUrl);
        if (!matcher.find()) {
            throw new IllegalStateException("The datasource URL has no databaseName property: " + jdbcUrl);
        }
        return matcher.group(2);
    }

    /** The same SQL Server JDBC URL, pointing at the {@code master} database instead. */
    static String masterUrl(String jdbcUrl) {
        databaseName(jdbcUrl); // fails when there is no databaseName to replace
        return DATABASE_NAME.matcher(jdbcUrl).replaceFirst("$1master");
    }
}
