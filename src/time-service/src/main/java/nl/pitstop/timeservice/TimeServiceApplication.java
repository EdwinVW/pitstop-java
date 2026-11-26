package nl.pitstop.timeservice;

import java.time.Clock;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;

/**
 * Entry point of the TimeService.
 *
 * <p>A non-web Spring Boot application (no web starter on the classpath). The {@link TimeWorker} does the
 * work; {@code spring.main.keep-alive} keeps the JVM running between its checks.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class TimeServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(TimeServiceApplication.class, args);
    }

    /**
     * The clock the worker reads the current time from: the local time of the host/container (the system
     * default zone). Tests pass their own clock instead.
     */
    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }
}
