package nl.pitstop.workshopmanagementeventhandler;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

/** The shared settings in application.yml. */
class ApplicationConfigurationTest {

    @Test
    void applicationYml_ApplicationName_IsTheProjectName() throws IOException {
        // Read application.yml directly: starting the Spring context would need SQL Server and RabbitMQ.
        List<PropertySource<?>> sources = new YamlPropertySourceLoader()
                .load("application.yml", new ClassPathResource("application.yml"));

        // spring.application.name is also the OpenTelemetry service.name in Seq.
        PropertySource<?> defaults = sources.get(0);
        assertThat(defaults.getProperty("spring.application.name"))
                .hasToString("WorkshopManagementEventHandler");
    }
}
