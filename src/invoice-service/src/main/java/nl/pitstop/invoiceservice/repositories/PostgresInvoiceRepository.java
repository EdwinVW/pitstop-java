package nl.pitstop.invoiceservice.repositories;

import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import javax.sql.DataSource;

import nl.pitstop.infrastructure.messaging.Retry;
import nl.pitstop.invoiceservice.model.Customer;
import nl.pitstop.invoiceservice.model.Invoice;
import nl.pitstop.invoiceservice.model.MaintenanceJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * PostgreSQL implementation of the {@link InvoiceRepository}, on {@link JdbcClient} (plain SQL).
 *
 * <p>The constructor creates the database {@code Invoicing} and its tables when they do not
 * exist yet, retrying 10 times with 10 seconds in between while PostgreSQL is starting. The SQL statements
 * use named {@code :Name} parameters.
 *
 * <p>Table and column names are unquoted, so PostgreSQL folds them to lowercase ({@code maintenancejob},
 * {@code invoicesent}); never quote them. {@code JdbcClient} still maps the lowercase columns of
 * {@code select *} to the camelCase record components (it matches names case-insensitively).
 *
 * <p>A Spring singleton, initialized once at startup. The class holds no per-message state, so the singleton is
 * thread-safe.
 */
public class PostgresInvoiceRepository implements InvoiceRepository {

    private static final Logger log = LoggerFactory.getLogger(PostgresInvoiceRepository.class);

    private static final int DB_INIT_RETRIES = 10;
    private static final Duration DB_INIT_RETRY_DELAY = Duration.ofSeconds(10);

    private final JdbcClient jdbcClient;

    /**
     * @param dataSource the (pooled) DataSource for the {@code Invoicing} database
     * @param url        the JDBC URL of that DataSource; used to derive the connection to the {@code postgres}
     *                   maintenance database, which creates the {@code Invoicing} database
     * @param username   PostgreSQL user name
     * @param password   PostgreSQL password
     */
    public PostgresInvoiceRepository(DataSource dataSource, String url, String username, String password) {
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
                "insert into MaintenanceJob(JobId, LicenseNumber, CustomerId, Description, Finished, InvoiceSent) " +
                "values(:JobId, :LicenseNumber, :CustomerId, :Description, false, false);";
        jdbcClient.sql(sql)
                .param("JobId", job.jobId())
                .param("LicenseNumber", job.licenseNumber())
                .param("CustomerId", job.customerId())
                .param("Description", job.description())
                .update();
    }

    @Override
    public void registerCustomer(Customer customer) {
        String sql =
                "insert into Customer(CustomerId, Name, Address, PostalCode, City) " +
                "values(:CustomerId, :Name, :Address, :PostalCode, :City);";
        jdbcClient.sql(sql)
                .param("CustomerId", customer.customerId())
                .param("Name", customer.name())
                .param("Address", customer.address())
                .param("PostalCode", customer.postalCode())
                .param("City", customer.city())
                .update();
    }

    @Override
    public void markMaintenanceJobAsFinished(String jobId, LocalDateTime startTime, LocalDateTime endTime) {
        // An unknown job id updates 0 rows, silently.
        String query =
                "update MaintenanceJob " +
                "set StartTime = :StartTime, " +
                "    EndTime = :EndTime, " +
                "    Finished = true " +
                "where JobId = :JobId";
        jdbcClient.sql(query)
                .param("JobId", jobId)
                .param("StartTime", startTime)
                .param("EndTime", endTime)
                .update();
    }

    @Override
    public List<MaintenanceJob> getMaintenanceJobsToBeInvoiced() {
        // No "order by": the order (and so the order of the invoices) is up to PostgreSQL.
        String query =
                "select * from MaintenanceJob " +
                "where Finished = true " +
                "and InvoiceSent = false";
        return jdbcClient.sql(query)
                .query(MaintenanceJob.class)
                .list();
    }

    @Override
    public void registerInvoice(Invoice invoice) {
        // Known issue: two statements without a transaction: when the update fails, the invoice
        // is stored but its jobs are invoiced again on the next DayHasPassed. (The mail has already been sent
        // by the time this runs; see InvoiceWorker.)

        // persist invoice
        // Known issue: Amount is a numeric(5,2) column, so an amount of 1000 or more fails here
        // with a numeric field overflow (SQLState 22003).
        String sql =
                "insert into Invoice(InvoiceId, InvoiceDate, CustomerId, Amount, Specification, JobIds) " +
                "values(:InvoiceId, :InvoiceDate, :CustomerId, :Amount, :Specification, :JobIds);";
        jdbcClient.sql(sql)
                .param("InvoiceId", invoice.invoiceId())
                .param("InvoiceDate", invoice.invoiceDate())
                .param("CustomerId", invoice.customerId())
                .param("Amount", invoice.amount())
                .param("Specification", invoice.specification())
                .param("JobIds", invoice.jobIds())
                .update();

        // update jobs to indicate invoice sent
        // One statement per job id, without a transaction.
        sql =
                "update MaintenanceJob " +
                "set InvoiceSent = true " +
                "where JobId = :JobId ";
        // limit -1 keeps empty parts (they cannot occur: job ids are never empty).
        for (String jobId : invoice.jobIds().split("\\|", -1)) {
            jdbcClient.sql(sql).param("JobId", jobId).update();
        }
    }

    private void initializeDb(String url, String username, String password) throws SQLException {
        // create database (on the postgres maintenance database; the Invoicing database may not exist yet)
        PostgresDatabaseCreator.createIfNotExists(url, username, password);

        // create tables
        String createTablesSql = "CREATE TABLE IF NOT EXISTS Customer (" +
                "  CustomerId varchar(50) NOT NULL," +
                "  Name varchar(50) NOT NULL," +
                "  Address varchar(50)," +
                "  PostalCode varchar(50)," +
                "  City varchar(50)," +
                "  PRIMARY KEY(CustomerId));" +

                "CREATE TABLE IF NOT EXISTS MaintenanceJob (" +
                "  JobId varchar(50) NOT NULL," +
                "  LicenseNumber varchar(50) NOT NULL," +
                "  CustomerId varchar(50) NOT NULL," +
                "  Description varchar(250) NOT NULL," +
                "  StartTime timestamp NULL," +
                "  EndTime timestamp NULL," +
                "  Finished boolean NOT NULL," +
                "  InvoiceSent boolean NOT NULL," +
                "  PRIMARY KEY(JobId));" +

                "CREATE TABLE IF NOT EXISTS Invoice (" +
                "  InvoiceId varchar(50) NOT NULL," +
                "  InvoiceDate timestamp NOT NULL," +
                "  CustomerId varchar(50) NOT NULL," +
                "  Amount numeric(5,2) NOT NULL," +
                "  Specification text," +
                "  JobIds varchar(250)," +
                "  PRIMARY KEY(InvoiceId));";
        jdbcClient.sql(createTablesSql).update();
    }
}
