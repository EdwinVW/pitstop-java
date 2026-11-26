package nl.pitstop.workshopmanagementeventhandler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import nl.pitstop.infrastructure.messaging.configuration.InvalidConfigurationException;
import nl.pitstop.infrastructure.messaging.configuration.RabbitMqSettings;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

/** Proves that the library's {@link RabbitMqSettings} record binds from {@code pitstop.rabbitmq-handler.*}. */
class MessagingConfigurationTest {

    @Test
    void bindRabbitMqHandlerSettings_AllSettings_BindsThemWithRelaxedNames() {
        Binder binder = binderFor(Map.of(
                "pitstop.rabbitmq-handler.host", "rabbitmq",
                "pitstop.rabbitmq-handler.port", "5673",
                "pitstop.rabbitmq-handler.virtual-host", "pitstop",
                "pitstop.rabbitmq-handler.username", "rabbitmquser",
                "pitstop.rabbitmq-handler.password", "secret",
                "pitstop.rabbitmq-handler.exchange", "Pitstop",
                "pitstop.rabbitmq-handler.queue", "WorkshopManagement",
                "pitstop.rabbitmq-handler.routing-key", ""));

        RabbitMqSettings settings = MessagingConfiguration.bindRabbitMqHandlerSettings(binder);

        assertThat(settings).isEqualTo(new RabbitMqSettings(
                "rabbitmq", "pitstop", 5673, "rabbitmquser", "secret", "Pitstop", "WorkshopManagement", ""));
    }

    @Test
    void bindRabbitMqHandlerSettings_OptionalSettingsMissing_UsesLibraryDefaults() {
        Binder binder = binderFor(Map.of(
                "pitstop.rabbitmq-handler.host", "localhost",
                "pitstop.rabbitmq-handler.username", "rabbitmquser",
                "pitstop.rabbitmq-handler.password", "secret",
                "pitstop.rabbitmq-handler.exchange", "Pitstop",
                "pitstop.rabbitmq-handler.queue", "WorkshopManagement"));

        RabbitMqSettings settings = MessagingConfiguration.bindRabbitMqHandlerSettings(binder);

        assertThat(settings.port()).isEqualTo(RabbitMqSettings.DEFAULT_PORT);
        assertThat(settings.virtualHost()).isEqualTo(RabbitMqSettings.DEFAULT_VIRTUAL_HOST);
        assertThat(settings.routingKey()).isEmpty();
    }

    @Test
    void bindRabbitMqHandlerSettings_SectionMissing_ValidationReportsMissingSettings() {
        RabbitMqSettings settings = MessagingConfiguration.bindRabbitMqHandlerSettings(binderFor(Map.of()));

        assertThatThrownBy(() -> settings.validate(true))
                .isInstanceOf(InvalidConfigurationException.class)
                .hasMessageContaining("'host'")
                .hasMessageContaining("'queue'");
    }

    private static Binder binderFor(Map<String, String> properties) {
        return new Binder(new MapConfigurationPropertySource(properties));
    }
}
