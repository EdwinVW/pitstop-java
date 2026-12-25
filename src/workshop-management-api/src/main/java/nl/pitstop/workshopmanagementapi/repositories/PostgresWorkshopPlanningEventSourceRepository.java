package nl.pitstop.workshopmanagementapi.repositories;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.sql.DataSource;

import nl.pitstop.infrastructure.messaging.Event;
import nl.pitstop.infrastructure.messaging.MessageSerializer;
import nl.pitstop.infrastructure.messaging.Retry;
import nl.pitstop.workshopmanagementapi.domain.entities.WorkshopPlanning;
import nl.pitstop.workshopmanagementapi.events.MaintenanceJobFinished;
import nl.pitstop.workshopmanagementapi.events.MaintenanceJobPlanned;
import nl.pitstop.workshopmanagementapi.events.WorkshopPlanningCreated;
import nl.pitstop.workshopmanagementapi.events.WorkshopPlanningEvent;
import nl.pitstop.workshopmanagementapi.repositories.model.Aggregate;
import nl.pitstop.workshopmanagementapi.repositories.model.AggregateEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import tools.jackson.databind.ObjectWriter;

/**
 * The event store of the workshop plannings, in PostgreSQL on {@link JdbcClient} (plain SQL).
 *
 * <p>Two tables: {@code WorkshopPlanning} (one row per aggregate with its current version) and
 * {@code WorkshopPlanningEvent} (one row per event: version, timestamp, message type and the event as indented JSON).
 * The SQL statements use named {@code :Name} parameters. Names are unquoted PascalCase, which PostgreSQL folds to the
 * lowercase names of the tables ({@code workshopplanning}, {@code currentversion}); never quote them.
 *
 * <p>Flow:
 * <ul>
 *   <li>The constructor creates the database {@code WorkshopManagementEventStore} and its tables when they do not
 *       exist yet, retrying 10 times with 10 seconds in between.</li>
 *   <li>Every {@link #getById}/{@link #save} opens its own connection, retrying the <em>open</em> 5 times with
 *       5 seconds in between, and
 *       works on that one connection. That is why this class takes a connection from the pool itself (and wraps
 *       it in a {@link SingleConnectionDataSource} for the {@link JdbcClient}) instead of using Spring's
 *       transaction management: the retry must cover only the open, never the work (a retried save would retry
 *       a {@link ConcurrencyException}).</li>
 *   <li>{@link #save} runs in one transaction with optimistic concurrency: the {@code WorkshopPlanning} row is
 *       inserted (new aggregate) or updated {@code where CurrentVersion = originalVersion}; 0 rows affected →
 *       rollback + {@link ConcurrencyException}. PostgreSQL aborts a transaction after any error, so every error
 *       ends the transaction: the {@code finally} always rolls back when the commit wasn't reached.</li>
 * </ul>
 *
 * <p>A Spring singleton: the database initialization runs once, at startup. The class holds no per-request state, so the
 * singleton is thread-safe.
 */
public class PostgresWorkshopPlanningEventSourceRepository implements EventSourceRepository<WorkshopPlanning> {

    private static final Logger log = LoggerFactory.getLogger(PostgresWorkshopPlanningEventSourceRepository.class);

    private static final int DB_INIT_RETRIES = 10;
    private static final Duration DB_INIT_RETRY_DELAY = Duration.ofSeconds(10);
    private static final int CONNECT_RETRIES = 5;
    private static final Duration CONNECT_RETRY_DELAY = Duration.ofSeconds(5);

    /**
     * The event-type registry: {@code MessageType} column → event record. An explicit map instead of a
     * reflection-based lookup by name: simpler and safe. It is complete: {@code PostgresWorkshopPlanningEventSourceRepositoryTests} checks it
     * against the permitted subclasses of the sealed {@link WorkshopPlanningEvent}.
     */
    static final Map<String, Class<? extends WorkshopPlanningEvent>> EVENT_TYPES = Map.of(
            "WorkshopPlanningCreated", WorkshopPlanningCreated.class,
            "MaintenanceJobPlanned", MaintenanceJobPlanned.class,
            "MaintenanceJobFinished", MaintenanceJobFinished.class);

    /** The stored JSON is indented (camelCase, ADR-0010). */
    private static final ObjectWriter INDENTED_WRITER = MessageSerializer.jsonMapper().writerWithDefaultPrettyPrinter();

    private final DataSource dataSource;
    private final Clock clock;

    /**
     * @param dataSource the (pooled) DataSource for the {@code WorkshopManagementEventStore} database
     * @param url        the JDBC URL of that DataSource; used to create the database (via the {@code postgres}
     *                   maintenance database)
     * @param username   PostgreSQL user name
     * @param password   PostgreSQL password
     * @param clock      the clock for the {@code Timestamp} of the stored events
     */
    public PostgresWorkshopPlanningEventSourceRepository(DataSource dataSource, String url, String username,
            String password, Clock clock) {
        this.dataSource = dataSource;
        this.clock = clock;

        // init db
        log.info("Initialize Database");
        Retry.run(DB_INIT_RETRIES, DB_INIT_RETRY_DELAY, "connecting to DB",
                () -> initializeDatabase(url, username, password));
    }

    @Override
    public WorkshopPlanning getById(String aggregateId) {
        return withOpenConnection((db, conn) -> {
            // get aggregate (optional() throws on more than one row)
            Aggregate aggregate = db.sql("select * from WorkshopPlanning where Id = :Id")
                    .param("Id", aggregateId)
                    .query(Aggregate.class)
                    .optional()
                    .orElse(null);

            if (aggregate == null) {
                return null;
            }

            // get events
            List<AggregateEvent> aggregateEvents = db
                    .sql("select * from WorkshopPlanningEvent where Id = :Id order by Version;")
                    .param("Id", aggregateId)
                    .query(AggregateEvent.class)
                    .list();

            List<WorkshopPlanningEvent> events = new ArrayList<>();
            for (AggregateEvent aggregateEvent : aggregateEvents) {
                events.add(deserializeEventData(aggregateEvent.messageType(), aggregateEvent.eventData()));
            }
            // The aggregate id is the date, formatted yyyy-MM-dd.
            return new WorkshopPlanning(LocalDate.parse(aggregateId), events);
        });
    }

    @Override
    public void save(String aggregateId, int originalVersion, int newVersion, List<? extends Event> newEvents) {
        withOpenConnection((db, conn) -> {
            // BeginTransaction()
            conn.setAutoCommit(false);
            boolean committed = false;
            try {
                // store aggregate
                int affectedRows;
                Aggregate aggregate = db.sql("select * from WorkshopPlanning where Id = :Id")
                        .param("Id", aggregateId)
                        .query(Aggregate.class)
                        .optional()
                        .orElse(null);

                if (aggregate != null) {
                    // update existing aggregate
                    affectedRows = db.sql("""
                                    update WorkshopPlanning
                                      set CurrentVersion = :NewVersion
                                      where Id = :Id
                                      and CurrentVersion = :CurrentVersion;""")
                            .param("Id", aggregateId)
                            .param("NewVersion", newVersion)
                            .param("CurrentVersion", originalVersion)
                            .update();
                } else {
                    // insert new aggregate
                    // Known issue: when another request inserts the same new aggregate between the select above and
                    // this insert, the insert fails with a unique violation (SQLState 23505) instead of a
                    // ConcurrencyException, so the client gets a 500.
                    affectedRows = db.sql("insert into WorkshopPlanning (Id, CurrentVersion) values (:Id, :CurrentVersion)")
                            .param("Id", aggregateId)
                            .param("CurrentVersion", newVersion)
                            .update();
                }

                // check concurrency (the rollback is in the finally)
                if (affectedRows == 0) {
                    throw new ConcurrencyException();
                }

                // store events
                int eventVersion = originalVersion;
                for (Event e : newEvents) {
                    eventVersion++;
                    db.sql("""
                                    insert into WorkshopPlanningEvent (Id, Version, Timestamp, MessageType, EventData)
                                      values (:Id, :NewVersion, :Timestamp, :MessageType, :EventData);""")
                            .param("Id", aggregateId)
                            .param("NewVersion", eventVersion)
                            .param("Timestamp", LocalDateTime.now(clock))
                            .param("MessageType", e.messageType())
                            .param("EventData", serializeEventData(e))
                            .update();
                }

                // commit
                conn.commit();
                committed = true;
            } finally {
                // Rolls back on a concurrency conflict and on any other error. In PostgreSQL a failed statement
                // aborts the whole transaction, so nothing may run on it after an error but this rollback. The
                // connection goes back to the pool in auto-commit mode.
                if (!committed) {
                    conn.rollback();
                }
                conn.setAutoCommit(true);
            }
            return null;
        });
    }

    /** The work done on one open connection: a {@link JdbcClient} on that connection, plus the connection itself. */
    @FunctionalInterface
    private interface ConnectionWork<T> {
        T run(JdbcClient db, Connection conn) throws SQLException;
    }

    /**
     * Opens a connection (with retry), runs the work on it and closes it (returns it to the pool).
     */
    private <T> T withOpenConnection(ConnectionWork<T> work) {
        // Retry logs the retries with log.error ("Error connecting to DB. Retrying in 5 sec."), so they reach Seq.
        Connection conn = Retry.run(CONNECT_RETRIES, CONNECT_RETRY_DELAY, "connecting to DB",
                () -> dataSource.getConnection());
        try (conn) {
            // suppressClose: the JdbcClient must not close the connection after each statement.
            JdbcClient db = JdbcClient.create(new SingleConnectionDataSource(conn, true));
            return work.run(db, conn);
        } catch (SQLException ex) {
            // Only commit/rollback/setAutoCommit/close throw a raw SQLException; JdbcClient translates its own.
            throw new DataAccessResourceFailureException("Error accessing the event store", ex);
        }
    }

    private void initializeDatabase(String url, String username, String password) throws SQLException {
        // create database
        // PostgreSQL has no CREATE DATABASE IF NOT EXISTS; the creator checks pg_database on the maintenance database.
        PostgresDatabaseCreator.createIfNotExists(url, username, password);

        // create tables (one statement per call, so no driver support for multi-statement strings is needed)
        // Timestamp is a timestamp without time zone: the LocalDateTime of the instance's clock.
        JdbcClient db = JdbcClient.create(dataSource);
        db.sql("""
                CREATE TABLE IF NOT EXISTS WorkshopPlanning (
                    Id varchar(50) NOT NULL,
                    CurrentVersion int NOT NULL,
                PRIMARY KEY(Id))""").update();
        db.sql("""
                CREATE TABLE IF NOT EXISTS WorkshopPlanningEvent (
                    Id varchar(50) NOT NULL REFERENCES WorkshopPlanning(Id),
                    Version int NOT NULL,
                    Timestamp timestamp NOT NULL,
                    MessageType varchar(75) NOT NULL,
                    EventData text,
                PRIMARY KEY(Id, Version))""").update();
    }

    /** Serializes an event to indented JSON (the {@code EventData} column). */
    static String serializeEventData(Event eventData) {
        return INDENTED_WRITER.writeValueAsString(eventData);
    }

    /**
     * Deserializes the {@code EventData} JSON into the event record registered for the message type.
     *
     * @throws IllegalStateException for a message type that is not in the registry
     */
    static WorkshopPlanningEvent deserializeEventData(String messageType, String eventData) {
        Class<? extends WorkshopPlanningEvent> eventType = EVENT_TYPES.get(messageType);
        if (eventType == null) {
            throw new IllegalStateException("Unknown event type '%s' in the event store.".formatted(messageType));
        }
        return MessageSerializer.deserialize(eventData, eventType);
    }
}
