package nl.pitstop.workshopmanagementapi.configuration;

import java.time.Clock;

import javax.sql.DataSource;

import com.zaxxer.hikari.HikariDataSource;
import nl.pitstop.workshopmanagementapi.domain.entities.WorkshopPlanning;
import nl.pitstop.workshopmanagementapi.repositories.EventSourceRepository;
import nl.pitstop.workshopmanagementapi.repositories.PostgresRefDataRepository;
import nl.pitstop.workshopmanagementapi.repositories.PostgresWorkshopPlanningEventSourceRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The two databases and the repositories on top of them.
 *
 * <p>Two DataSources, so they are configured by hand: Spring Boot's DataSource auto-configuration only creates one
 * (from {@code spring.datasource.*}), and backs off as soon as a DataSource bean exists. The auto-configurations
 * that need a single DataSource ({@code JdbcClient}, transaction manager) back off as well, which is fine: the
 * repositories create their own {@code JdbcClient}. Actuator's database health indicator does use both: {@code /hc}
 * checks each DataSource (the health components are named after the beans).
 *
 * <p>Hikari connects lazily, so neither pool fails at startup when its database does not exist yet.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ConnectionStrings.class)
public class PersistenceConfiguration {

    /** {@code EventStoreCN}: the pool for the {@code WorkshopManagementEventStore} database. */
    @Bean
    HikariDataSource eventStoreDataSource(ConnectionStrings connectionStrings) {
        return createDataSource("EventStore", connectionStrings.eventStore());
    }

    /** {@code WorkshopManagementCN}: the pool for the {@code WorkshopManagement} read database. */
    @Bean
    HikariDataSource workshopManagementDataSource(ConnectionStrings connectionStrings) {
        return createDataSource("WorkshopManagement", connectionStrings.workshopManagement());
    }

    /**
     * The event store. A singleton: the database initialization runs once, at startup; if it
     * finally fails, the bean creation fails and the service exits. The URL and credentials are passed too,
     * because the repository creates the database through the {@code postgres} maintenance database.
     */
    @Bean
    EventSourceRepository<WorkshopPlanning> workshopPlanningRepository(
            @Qualifier("eventStoreDataSource") DataSource eventStoreDataSource, ConnectionStrings connectionStrings,
            Clock clock) {
        ConnectionStrings.Connection eventStore = connectionStrings.eventStore();
        return new PostgresWorkshopPlanningEventSourceRepository(eventStoreDataSource, eventStore.url(),
                eventStore.username(), eventStore.password(), clock);
    }

    /**
     * The reference data: one {@code PostgresRefDataRepository} singleton that serves both interfaces.
     */
    @Bean
    PostgresRefDataRepository refDataRepository(
            @Qualifier("workshopManagementDataSource") DataSource workshopManagementDataSource) {
        return new PostgresRefDataRepository(workshopManagementDataSource);
    }

    private static HikariDataSource createDataSource(String poolName, ConnectionStrings.Connection connection) {
        HikariDataSource dataSource = new HikariDataSource();
        // A pool name per database, so Hikari's log lines tell the two pools apart.
        dataSource.setPoolName(poolName);
        dataSource.setJdbcUrl(connection.url());
        dataSource.setUsername(connection.username());
        dataSource.setPassword(connection.password());
        return dataSource;
    }
}
