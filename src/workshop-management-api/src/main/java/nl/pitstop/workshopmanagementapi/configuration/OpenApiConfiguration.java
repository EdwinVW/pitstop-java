package nl.pitstop.workshopmanagementapi.configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The OpenAPI document: title "WorkshopManagement API", version "v1".
 * The document and UI paths are set in application.yml ({@code springdoc.*}).
 */
@Configuration
public class OpenApiConfiguration {

    @Bean
    public OpenAPI openApi() {
        return new OpenAPI().info(new Info().title("WorkshopManagement API").version("v1"));
    }
}
