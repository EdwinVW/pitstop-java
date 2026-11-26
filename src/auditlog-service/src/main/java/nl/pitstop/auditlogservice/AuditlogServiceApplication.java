package nl.pitstop.auditlogservice;

import java.time.Clock;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;

/**
 * Entry point of the AuditlogService.
 *
 * <p>A non-web Spring Boot application (no web starter on the classpath). The {@link AuditLogWorker}
 * does the work; {@code spring.main.keep-alive} keeps the JVM running while it waits for messages.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class AuditlogServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuditlogServiceApplication.class, args);
    }

    /**
     * The clock the worker reads the current time from: the local time of the host/container (the system
     * default zone). Tests pass a fixed clock instead.
     */
    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }
}
