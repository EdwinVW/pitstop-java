package nl.pitstop.workshopmanagementapi;

import java.time.Clock;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

/**
 * Entry point of the WorkshopManagementAPI.
 *
 * <p>Most of the wiring is auto-configured by Spring Boot from {@code application.yml}: MVC, health checks on
 * {@code /hc} (one indicator per DataSource), Swagger and the static {@code index.html}. What remains explicit lives in the
 * {@code configuration} package: the two DataSources and the repositories
 * ({@link nl.pitstop.workshopmanagementapi.configuration.PersistenceConfiguration}), the publisher and the
 * OpenAPI document. The command handlers are {@code @Component}s.
 */
@SpringBootApplication
public class WorkshopManagementApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(WorkshopManagementApiApplication.class, args);
    }

    /**
     * The clock for the {@code Timestamp} of the stored events; tests use their own.
     */
    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }
}
