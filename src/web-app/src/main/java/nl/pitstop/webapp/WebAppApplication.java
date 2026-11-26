package nl.pitstop.webapp;

import java.time.Clock;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;

/**
 * Entry point of the WebApp.
 *
 * <p>Most of the wiring is auto-configured by Spring Boot:
 * <ul>
 *   <li>Spring MVC + Thymeleaf ({@code templates/}).</li>
 *   <li>The static files in {@code static/}.</li>
 *   <li>Actuator health on {@code /hc}.</li>
 *   <li>The error page {@code templates/error.html} (see {@code ErrorPageController}).</li>
 *   <li>The REST clients: the {@code Rest*Api} components in {@code restclients}.</li>
 * </ul>
 * There is no HSTS header: it only applies to HTTPS responses, and the WebApp serves plain HTTP.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class WebAppApplication {

    public static void main(String[] args) {
        SpringApplication.run(WebAppApplication.class, args);
    }

    /** The clock behind "today" in the workshop planning; tests pass a fixed one. */
    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }
}
