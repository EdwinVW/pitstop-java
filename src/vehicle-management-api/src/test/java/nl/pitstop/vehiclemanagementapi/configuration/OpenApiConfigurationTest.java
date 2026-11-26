package nl.pitstop.vehiclemanagementapi.configuration;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

/** The OpenAPI document title and the Swagger UI label both name the VehicleManagement API. */
class OpenApiConfigurationTest {

    @Test
    void openApi_HasVehicleManagementTitleAndVersion() {
        var info = new OpenApiConfiguration().openApi().getInfo();

        assertThat(info.getTitle()).isEqualTo("VehicleManagement API");
        assertThat(info.getVersion()).isEqualTo("v1");
    }

    @Test
    void applicationYml_SwaggerUiLabel_IsVehicleManagement() throws IOException {
        // Read application.yml directly: starting the Spring context would need SQL Server and RabbitMQ.
        List<PropertySource<?>> sources = new YamlPropertySourceLoader()
                .load("application.yml", new ClassPathResource("application.yml"));

        PropertySource<?> defaults = sources.get(0);
        assertThat(defaults.getProperty("springdoc.swagger-ui.urls[0].name"))
                .hasToString("VehicleManagement API - v1");
        assertThat(defaults.getProperty("springdoc.swagger-ui.urls[0].url"))
                .hasToString("/swagger/v1/swagger.json");
    }
}
