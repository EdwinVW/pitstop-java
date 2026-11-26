package nl.pitstop.vehiclemanagementapi.configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The OpenAPI document: title "VehicleManagement API", version "v1".
 * The document and UI paths and the Swagger UI label ("VehicleManagement API - v1") are set in
 * application.yml ({@code springdoc.*}).
 */
@Configuration
public class OpenApiConfiguration {

    @Bean
    public OpenAPI openApi() {
        return new OpenAPI().info(new Info().title("VehicleManagement API").version("v1"));
    }
}
