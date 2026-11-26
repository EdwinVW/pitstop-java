package nl.pitstop.workshopmanagementeventhandler;

import nl.pitstop.infrastructure.messaging.MessageHandler;
import nl.pitstop.infrastructure.messaging.RabbitMqMessageHandler;
import nl.pitstop.infrastructure.messaging.configuration.RabbitMqSettings;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * Registers the RabbitMQ message handler.
 */
@Configuration(proxyBeanMethods = false)
class MessagingConfiguration {

    static final String HANDLER_SETTINGS_PREFIX = "pitstop.rabbitmq-handler";

    /**
     * The handler settings, bound from {@code pitstop.rabbitmq-handler.*}.
     * Environment variables override them through relaxed binding, e.g.
     * {@code PITSTOP_RABBITMQHANDLER_HOST}.
     *
     * <p>Why the {@link Binder} instead of {@code @ConfigurationProperties}: {@link RabbitMqSettings} is an
     * immutable record from the messaging library, which has no Spring dependency, so it cannot carry the
     * annotation. {@code @ConfigurationProperties} on a {@code @Bean} method binds through setters, which a
     * record does not have. The Binder binds through the record's constructor, with the same relaxed
     * binding rules. {@code bindOrCreate} returns a settings object with only defaults when the section is
     * missing, so the handler's {@code validate(true)} reports every missing setting by name.
     */
    @Bean
    RabbitMqSettings rabbitMqHandlerSettings(Environment environment) {
        return bindRabbitMqHandlerSettings(Binder.get(environment));
    }

    /** The handler that delivers the messages from the {@code WorkshopManagement} queue to the worker. */
    @Bean
    MessageHandler messageHandler(RabbitMqSettings rabbitMqHandlerSettings) {
        return new RabbitMqMessageHandler(rabbitMqHandlerSettings);
    }

    static RabbitMqSettings bindRabbitMqHandlerSettings(Binder binder) {
        return binder.bindOrCreate(HANDLER_SETTINGS_PREFIX, RabbitMqSettings.class);
    }
}
