package nl.pitstop.vehiclemanagementapi.configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The OpenAPI document: title "VehicleManagement API", version "v1".
 * The document and UI paths are set in application.yml ({@code springdoc.*}).
 *
 * <p>The title is correct here; only the Swagger UI label in application.yml has the copy-paste error
 * "CustomerManagement API - v1" (known issue Q10).
 */
@Configuration
public class OpenApiConfiguration {

    @Bean
    public OpenAPI openApi() {
        return new OpenAPI().info(new Info().title("VehicleManagement API").version("v1"));
    }
}
