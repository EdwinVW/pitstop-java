package nl.pitstop.customermanagementapi;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the CustomerManagementAPI.
 *
 * <p>Most of the wiring is auto-configured by Spring Boot from {@code application.yml}: MVC, the
 * DataSource + JPA, health checks on {@code /hc}, Swagger and the static {@code index.html}. What remains explicit lives in the
 * {@code configuration} package (publisher, OpenAPI document) and in
 * {@link nl.pitstop.customermanagementapi.dataaccess.DatabaseInitializer}.
 */
@SpringBootApplication
public class CustomerManagementApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(CustomerManagementApiApplication.class, args);
    }
}
