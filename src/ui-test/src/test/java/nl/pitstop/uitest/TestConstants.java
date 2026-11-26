package nl.pitstop.uitest;

import java.net.URI;
import java.time.Duration;

/**
 * Settings of the UI test.
 *
 * <p>Every value has a default, and each one can be overridden with a system property ({@code mvn test -Dgroups=e2e -Dpitstop.uitest.headless=false}) or an
 * environment variable ({@code PITSTOP_UITEST_HEADLESS=false}); the system property wins. That lets the same test run
 * against another host.
 */
public final class TestConstants {

    /** The WebApp's start page. */
    public static final URI PITSTOP_START_URL =
            URI.create(setting("pitstop.uitest.start-url", "PITSTOP_UITEST_STARTURL", "http://localhost:7005"));

    /**
     * Delay to allow the WorkshopManagementEventHandler to process events via RabbitMQ and build its local cache
     * of customers and vehicles.
     *
     * <p>Known issue (Q68): the scenario never uses this delay; it relies on the page navigations between
     * registering the vehicle and selecting it on the "schedule maintenance" page taking longer than the
     * replication.
     */
    public static final Duration EVENT_PROCESSING_DELAY = Duration.ofSeconds(2);

    /** Delay to allow the database cleanup to fully complete. */
    public static final Duration DATABASE_CLEANUP_DELAY = Duration.ofSeconds(1);

    /**
     * The JDBC URL of the SQL Server the database cleaner connects to ({@code localhost:1434}).
     * {@code encrypt=true;trustServerCertificate=true} follows the JDBC convention of the services.
     */
    public static final String SQL_URL = setting("pitstop.uitest.sql-url", "PITSTOP_UITEST_SQLURL",
            "jdbc:sqlserver://localhost:1434;encrypt=true;trustServerCertificate=true");

    public static final String SQL_USERNAME =
            setting("pitstop.uitest.sql-username", "PITSTOP_UITEST_SQLUSERNAME", "sa");

    // Demo credentials inline on purpose (backlog B2).
    public static final String SQL_PASSWORD =
            setting("pitstop.uitest.sql-password", "PITSTOP_UITEST_SQLPASSWORD", "8jkGh47hnDw89H@q8LN2");

    /**
     * Run the browser without a window. The default is headless, so the test also runs on a build server. Use {@code -Dpitstop.uitest.headless=false} to watch it.
     */
    public static final boolean HEADLESS =
            Boolean.parseBoolean(setting("pitstop.uitest.headless", "PITSTOP_UITEST_HEADLESS", "true"));

    /**
     * Playwright browser channel. The default is empty, which means the Chromium build that Playwright installs. Set it to {@code msedge} or
     * {@code chrome} to use an installed browser instead.
     */
    public static final String BROWSER_CHANNEL =
            setting("pitstop.uitest.browser-channel", "PITSTOP_UITEST_BROWSERCHANNEL", "");

    private TestConstants() {
    }

    /** The system property if set, otherwise the environment variable if set, otherwise the default. */
    static String setting(String systemProperty, String environmentVariable, String defaultValue) {
        String value = System.getProperty(systemProperty);
        if (value == null || value.isBlank()) {
            value = System.getenv(environmentVariable);
        }
        return value == null || value.isBlank() ? defaultValue : value;
    }
}
