package nl.pitstop.invoiceservice;

import java.time.Clock;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;

/**
 * Entry point of the InvoiceService.
 *
 * <p>A non-web Spring Boot application (no web starter on the classpath). The {@link InvoiceWorker}
 * does the work; {@code spring.main.keep-alive} keeps the JVM running while it waits for messages.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class InvoiceServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(InvoiceServiceApplication.class, args);
    }

    /**
     * The clock the worker reads the invoice date (and with it the invoice id) from: the local time of
     * the host/container (the system default zone).
     */
    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }
}
