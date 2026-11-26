package nl.pitstop.workshopmanagementeventhandler;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point of the WorkshopManagementEventHandler.
 *
 * <p>A non-web Spring Boot application (no web starter on the classpath). The {@link EventHandlerWorker}
 * does the work; {@code spring.main.keep-alive} keeps the JVM running while it waits for messages.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class WorkshopManagementEventHandlerApplication {

    public static void main(String[] args) {
        SpringApplication.run(WorkshopManagementEventHandlerApplication.class, args);
    }
}
