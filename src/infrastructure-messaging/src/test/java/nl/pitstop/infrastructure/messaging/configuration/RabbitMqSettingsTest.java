package nl.pitstop.infrastructure.messaging.configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class RabbitMqSettingsTest {

    private static RabbitMqSettings handlerSettings() {
        return new RabbitMqSettings("localhost", null, null, "rabbitmquser", "secret", "Pitstop", "Auditlog", null);
    }

    @Test
    void appliesDefaultsForVirtualHostPortAndRoutingKey() {
        RabbitMqSettings settings = handlerSettings();

        assertThat(settings.virtualHost()).isEqualTo("/");
        assertThat(settings.port()).isEqualTo(5672);
        assertThat(settings.routingKey()).isEmpty();
    }

    @Test
    void treatsEmptyVirtualHostAsDefault() {
        RabbitMqSettings settings = new RabbitMqSettings("localhost", "", 5673, "u", "p", "Pitstop", null, "key");

        assertThat(settings.virtualHost()).isEqualTo("/");
        assertThat(settings.port()).isEqualTo(5673);
        assertThat(settings.routingKey()).isEqualTo("key");
    }

    @Test
    void publisherSettingsWithoutQueueAreValid() {
        RabbitMqSettings settings = new RabbitMqSettings("localhost", null, null, "u", "p", "Pitstop", null, null);

        assertThatCode(() -> settings.validate(false)).doesNotThrowAnyException();
    }

    @Test
    void handlerSettingsWithQueueAreValid() {
        assertThatCode(() -> handlerSettings().validate(true)).doesNotThrowAnyException();
    }

    @Test
    void handlerSettingsWithoutQueueAreInvalid() {
        RabbitMqSettings settings = new RabbitMqSettings("localhost", null, null, "u", "p", "Pitstop", "", null);

        assertThatThrownBy(() -> settings.validate(true))
                .isInstanceOf(InvalidConfigurationException.class)
                .hasMessageContaining("Required config-setting 'queue' not found.");
    }

    @Test
    void reportsAllMissingRequiredSettingsAtOnce() {
        RabbitMqSettings settings = new RabbitMqSettings(null, null, null, "", null, null, null, null);

        assertThatThrownBy(() -> settings.validate(true))
                .isInstanceOf(InvalidConfigurationException.class)
                .hasMessageStartingWith("Invalid RabbitMQ configuration:")
                .hasMessageContaining("'host'")
                .hasMessageContaining("'username'")
                .hasMessageContaining("'password'")
                .hasMessageContaining("'exchange'")
                .hasMessageContaining("'queue'");
    }

    @Test
    void publisherValidationDoesNotRequireQueue() {
        RabbitMqSettings settings = new RabbitMqSettings(null, null, null, "u", "p", "Pitstop", null, null);

        assertThatThrownBy(() -> settings.validate(false))
                .isInstanceOf(InvalidConfigurationException.class)
                .hasMessageContaining("'host'")
                .hasMessageNotContaining("'queue'");
    }

    @Test
    void toStringMasksPassword() {
        RabbitMqSettings settings = handlerSettings();

        assertThat(settings.toString()).contains("password=******").doesNotContain("secret");
        assertThat(settings.maskedPassword()).isEqualTo("******");
    }
}
