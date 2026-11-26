package nl.pitstop.webapp.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Host and port of each API, e.g. {@code localhost:5100} (dev) or {@code customermanagementapi:5100} (prod).
 * Override with an environment variable, e.g. {@code PITSTOP_APISERVICELOCATIONS_CUSTOMERMANAGEMENTAPI}.
 *
 * <p>Each REST client turns its value into the base URL {@code http://<host:port>/api}.
 */
@ConfigurationProperties("pitstop.api-service-locations")
public record ApiServiceLocations(
        String customerManagementApi,
        String vehicleManagementApi,
        String workshopManagementApi) {

    /** The base URL of an API: {@code http://<host:port>/api}. */
    public static String baseUrl(String apiHostAndPort) {
        return "http://" + apiHostAndPort + "/api";
    }
}
