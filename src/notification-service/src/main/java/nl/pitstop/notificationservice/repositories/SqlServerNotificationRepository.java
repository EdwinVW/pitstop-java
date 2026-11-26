package nl.pitstop.notificationservice.repositories;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import javax.sql.DataSource;

import nl.pitstop.infrastructure.messaging.Retry;
import nl.pitstop.notificationservice.model.Customer;
import nl.pitstop.notificationservice.model.MaintenanceJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * SQL Server implementation of the {@link NotificationRepository}, on {@link JdbcClient} (plain SQL).
 *
 * <p>The constructor creates the database {@code Notification} and its tables when they do
 * not exist yet, retrying 10 times with 10 seconds in between while SQL Server is starting. The SQL
 * statements use named {@code :Name} parameters.
 *
 * <p>A Spring singleton, initialized once at startup. The class holds no per-message state, so the singleton is
 * thread-safe.
 */
public class SqlServerNotificationRepository implements NotificationRepository {

    private static final Logger log = LoggerFactory.getLogger(SqlServerNotificationRepository.class);

    private static final int DB_INIT_RETRIES = 10;
    private static final Duration DB_INIT_RETRY_DELAY = Duration.ofSeconds(10);

    private final JdbcClient jdbcClient;

    /**
     * @param dataSource the (pooled) DataSource for the {@code Notification} database
     * @param url        the JDBC URL of that DataSource; used to derive the connection to {@code master}
     * @param username   SQL Server user name
     * @param password   SQL Server password
     */
    public SqlServerNotificationRepository(DataSource dataSource, String url, String username, String password) {
        this.jdbcClient = JdbcClient.create(dataSource);

        // init db
        log.info("Initialize Database");
        Retry.run(DB_INIT_RETRIES, DB_INIT_RETRY_DELAY, "connecting to DB",
                () -> initializeDb(url, username, password));
    }

    @Override
    public Customer getCustomer(String customerId) {
        // The first row, or null when there is none.
        return jdbcClient.sql("select * from Customer where CustomerId = :CustomerId")
                .param("CustomerId", customerId)
                .query(Customer.class)
                .list()
                .stream()
                .findFirst()
                .orElse(null);
    }

    @Override
    public void registerMaintenanceJob(MaintenanceJob job) {
        String sql =
                "insert into MaintenanceJob(JobId, LicenseNumber, CustomerId, StartTime, Description) " +
                "values(:JobId, :LicenseNumber, :CustomerId, :StartTime, :Description);";
        jdbcClient.sql(sql)
                .param("JobId", job.jobId())
                .param("LicenseNumber", job.licenseNumber())
                .param("CustomerId", job.customerId())
                .param("StartTime", job.startTime())
                .param("Description", job.description())
                .update();
    }

    @Override
    public void registerCustomer(Customer customer) {
        String sql =
                "insert into Customer(CustomerId, Name, TelephoneNumber, EmailAddress) " +
                "values(:CustomerId, :Name, :TelephoneNumber, :EmailAddress);";
        jdbcClient.sql(sql)
                .param("CustomerId", customer.customerId())
                .param("Name", customer.name())
                .param("TelephoneNumber", customer.telephoneNumber())
                .param("EmailAddress", customer.emailAddress())
                .update();
    }

    @Override
    public List<MaintenanceJob> getMaintenanceJobsForToday(LocalDateTime date) {
        return jdbcClient.sql("select * from MaintenanceJob where StartTime >= :Today and StartTime < :Tomorrow")
                .param("Today", date.toLocalDate().atStartOfDay())
                .param("Tomorrow", date.plusDays(1).toLocalDate().atStartOfDay())
                .query(MaintenanceJob.class)
                .list();
    }

    @Override
    public void removeMaintenanceJobs(List<String> jobIds) {
        // One statement per job id, without a transaction.
        String sql =
                "delete MaintenanceJob " +
                "where JobId = :JobId;";
        for (String jobId : jobIds) {
            jdbcClient.sql(sql).param("JobId", jobId).update();
        }
    }

    private void initializeDb(String url, String username, String password) {
        // The master connection is derived by replacing "Notification" with "master" in the URL.
        // The database does not exist yet, so this first connection must go to master.
        DataSource masterDataSource = new DriverManagerDataSource(url.replace("Notification", "master"),
                username, password);

        // create database
        String createDatabaseSql =
                "IF NOT EXISTS(SELECT * FROM master.sys.databases WHERE name='Notification') CREATE DATABASE Notification;";
        JdbcClient.create(masterDataSource).sql(createDatabaseSql).update();

        // create tables
        String createTablesSql = "IF OBJECT_ID('Customer') IS NULL " +
                "CREATE TABLE Customer (" +
                "  CustomerId varchar(50) NOT NULL," +
                "  Name varchar(50) NOT NULL," +
                "  TelephoneNumber varchar(50)," +
                "  EmailAddress varchar(50)," +
                "  PRIMARY KEY(CustomerId));" +

                "IF OBJECT_ID('MaintenanceJob') IS NULL " +
                "CREATE TABLE MaintenanceJob (" +
                "  JobId varchar(50) NOT NULL," +
                "  LicenseNumber varchar(50) NOT NULL," +
                "  CustomerId varchar(50) NOT NULL," +
                "  StartTime datetime2 NOT NULL," +
                "  Description varchar(250) NOT NULL," +
                "  PRIMARY KEY(JobId));";
        jdbcClient.sql(createTablesSql).update();
    }
}
