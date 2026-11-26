package nl.pitstop.customermanagementapi.configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import nl.pitstop.infrastructure.messaging.configuration.InvalidConfigurationException;
import nl.pitstop.infrastructure.messaging.configuration.RabbitMqSettings;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.mock.env.MockEnvironment;

/** Proves that the library's {@link RabbitMqSettings} record binds from {@code pitstop.rabbitmq-publisher.*}. */
class MessagingConfigurationTest {

    @Test
    void bindRabbitMqPublisherSettings_AllSettings_BindsThemWithRelaxedNames() {
        Binder binder = binderFor(Map.of(
                "pitstop.rabbitmq-publisher.host", "rabbitmq",
                "pitstop.rabbitmq-publisher.port", "5673",
                "pitstop.rabbitmq-publisher.virtual-host", "pitstop",
                "pitstop.rabbitmq-publisher.username", "rabbitmquser",
                "pitstop.rabbitmq-publisher.password", "secret",
                "pitstop.rabbitmq-publisher.exchange", "Pitstop"));

        RabbitMqSettings settings = MessagingConfiguration.bindRabbitMqPublisherSettings(binder);

        assertThat(settings).isEqualTo(new RabbitMqSettings(
                "rabbitmq", "pitstop", 5673, "rabbitmquser", "secret", "Pitstop", null, ""));
    }

    @Test
    void bindRabbitMqPublisherSettings_OptionalSettingsMissing_UsesLibraryDefaults() {
        Binder binder = binderFor(Map.of(
                "pitstop.rabbitmq-publisher.host", "localhost",
                "pitstop.rabbitmq-publisher.username", "rabbitmquser",
                "pitstop.rabbitmq-publisher.password", "secret",
                "pitstop.rabbitmq-publisher.exchange", "Pitstop"));

        RabbitMqSettings settings = MessagingConfiguration.bindRabbitMqPublisherSettings(binder);

        assertThat(settings.port()).isEqualTo(RabbitMqSettings.DEFAULT_PORT);
        assertThat(settings.virtualHost()).isEqualTo(RabbitMqSettings.DEFAULT_VIRTUAL_HOST);
    }

    @Test
    void bindRabbitMqPublisherSettings_SectionMissing_ValidationReportsMissingSettings() {
        RabbitMqSettings settings = MessagingConfiguration.bindRabbitMqPublisherSettings(binderFor(Map.of()));

        assertThatThrownBy(() -> settings.validate(false))
                .isInstanceOf(InvalidConfigurationException.class)
                .hasMessageContaining("'host'")
                .hasMessageContaining("'exchange'");
    }

    @Test
    void bindRabbitMqPublisherSettings_EnvironmentVariable_OverridesYamlValue() {
        // PITSTOP_RABBITMQPUBLISHER_HOST overrides pitstop.rabbitmq-publisher.host. Spring only
        // applies the env-var naming rules to the property source named "systemEnvironment".
        MockEnvironment environment = new MockEnvironment()
                .withProperty("pitstop.rabbitmq-publisher.host", "localhost");
        environment.getPropertySources().addFirst(new SystemEnvironmentPropertySource(
                StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME,
                Map.of("PITSTOP_RABBITMQPUBLISHER_HOST", "rabbitmq")));

        RabbitMqSettings settings = MessagingConfiguration.bindRabbitMqPublisherSettings(Binder.get(environment));

        assertThat(settings.host()).isEqualTo("rabbitmq");
    }

    private static Binder binderFor(Map<String, String> properties) {
        return new Binder(new MapConfigurationPropertySource(properties));
    }
}
