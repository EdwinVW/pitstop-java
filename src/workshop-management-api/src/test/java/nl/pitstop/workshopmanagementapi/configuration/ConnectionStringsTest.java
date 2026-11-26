package nl.pitstop.workshopmanagementapi.configuration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.mock.env.MockEnvironment;

/** Proves that {@link ConnectionStrings} binds from {@code pitstop.connection-strings.*}, incl. env-var overrides. */
class ConnectionStringsTest {

    @Test
    void bind_YamlNamesAndEnvironmentVariables_BindBothConnections() {
        // Environment variables override both connections. Spring only applies the env-var naming rules to the property source named "systemEnvironment".
        MockEnvironment environment = new MockEnvironment()
                .withProperty("pitstop.connection-strings.event-store.url", "jdbc:sqlserver://localhost;databaseName=WorkshopManagementEventStore")
                .withProperty("pitstop.connection-strings.event-store.username", "sa")
                .withProperty("pitstop.connection-strings.event-store.password", "secret")
                .withProperty("pitstop.connection-strings.workshop-management.url", "jdbc:sqlserver://localhost;databaseName=WorkshopManagement");
        environment.getPropertySources().addFirst(new SystemEnvironmentPropertySource(
                StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME,
                Map.of("PITSTOP_CONNECTIONSTRINGS_WORKSHOPMANAGEMENT_URL",
                        "jdbc:sqlserver://sqlserver;databaseName=WorkshopManagement")));

        ConnectionStrings connectionStrings = Binder.get(environment)
                .bind("pitstop.connection-strings", ConnectionStrings.class).get();

        assertThat(connectionStrings.eventStore()).isEqualTo(new ConnectionStrings.Connection(
                "jdbc:sqlserver://localhost;databaseName=WorkshopManagementEventStore", "sa", "secret"));
        assertThat(connectionStrings.workshopManagement().url())
                .isEqualTo("jdbc:sqlserver://sqlserver;databaseName=WorkshopManagement");
    }
}
