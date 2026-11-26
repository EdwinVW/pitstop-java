package nl.pitstop.timeservice;

import nl.pitstop.infrastructure.messaging.MessagePublisher;
import nl.pitstop.infrastructure.messaging.RabbitMqMessagePublisher;
import nl.pitstop.infrastructure.messaging.configuration.RabbitMqSettings;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * Registers the RabbitMQ message publisher.
 */
@Configuration(proxyBeanMethods = false)
class MessagingConfiguration {

    static final String PUBLISHER_SETTINGS_PREFIX = "pitstop.rabbitmq-publisher";

    /**
     * The publisher settings, bound from {@code pitstop.rabbitmq-publisher.*}.
     * Environment variables override them through relaxed binding, e.g.
     * {@code PITSTOP_RABBITMQPUBLISHER_HOST}.
     *
     * <p>Why the {@link Binder} instead of {@code @ConfigurationProperties}: {@link RabbitMqSettings} is an
     * immutable record from the messaging library, which has no Spring dependency, so it cannot carry the
     * annotation. {@code @ConfigurationProperties} on a {@code @Bean} method binds through setters, which a
     * record does not have. The Binder binds through the record's constructor, with the same relaxed
     * binding rules. {@code bindOrCreate} returns a settings object with only defaults when the section is
     * missing, so the publisher's {@code validate(false)} reports every missing setting by name.
     */
    @Bean
    RabbitMqSettings rabbitMqPublisherSettings(Environment environment) {
        return bindRabbitMqPublisherSettings(Binder.get(environment));
    }

    /**
     * The publisher the {@link TimeWorker} uses to publish {@code DayHasPassed}.
     *
     * <p>A Spring singleton: one connection, opened at startup (with retry), closed on shutdown.
     * Spring calls {@code close()} only after {@link TimeWorker#stop()}, so the last check never publishes on a
     * closed connection.
     */
    @Bean(destroyMethod = "close")
    MessagePublisher messagePublisher(RabbitMqSettings rabbitMqPublisherSettings) {
        return new RabbitMqMessagePublisher(rabbitMqPublisherSettings);
    }

    static RabbitMqSettings bindRabbitMqPublisherSettings(Binder binder) {
        return binder.bindOrCreate(PUBLISHER_SETTINGS_PREFIX, RabbitMqSettings.class);
    }
}
