package nl.pitstop.infrastructure.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.BuiltinExchangeType;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import nl.pitstop.infrastructure.messaging.configuration.RabbitMqSettings;
import nl.pitstop.infrastructure.messaging.testmessages.DayHasPassed;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class RabbitMqMessagePublisherTest {

    private final RabbitMqSettings settings =
            new RabbitMqSettings("rabbitmq", "pitstop", 5673, "rabbitmquser", "secret", "Pitstop", null, null);
    private final ConnectionFactory connectionFactory = mock(ConnectionFactory.class);
    private final Connection connection = mock(Connection.class);
    private final Channel channel = mock(Channel.class);
    private RabbitMqMessagePublisher publisher;

    @BeforeEach
    void setUp() throws Exception {
        when(connectionFactory.newConnection()).thenReturn(connection);
        when(connection.createChannel()).thenReturn(channel);
        publisher = new RabbitMqMessagePublisher(settings, connectionFactory);
    }

    @Test
    void constructorConnectsAndDeclaresDurableFanoutExchange() throws Exception {
        verify(connectionFactory).setHost("rabbitmq");
        verify(connectionFactory).setVirtualHost("pitstop");
        verify(connectionFactory).setPort(5673);
        verify(connectionFactory).setUsername("rabbitmquser");
        verify(connectionFactory).setPassword("secret");
        verify(channel).exchangeDeclare("Pitstop", BuiltinExchangeType.FANOUT, true, false, null);
    }

    @Test
    void publishesJsonBodyWithMessageTypeHeaderAsTransientMessage() throws Exception {
        DayHasPassed message = new DayHasPassed(UUID.fromString("6c8d0e2f-7a9b-4c1d-9e5f-6a7b8c9d0eb5"));

        publisher.publishMessage(message.messageType(), message, "");

        ArgumentCaptor<AMQP.BasicProperties> properties = ArgumentCaptor.forClass(AMQP.BasicProperties.class);
        ArgumentCaptor<byte[]> body = ArgumentCaptor.forClass(byte[].class);
        verify(channel).basicPublish(eq("Pitstop"), eq(""), eq(false), properties.capture(), body.capture());
        assertThat(properties.getValue().getHeaders()).containsEntry("MessageType", "DayHasPassed");
        assertThat(properties.getValue().getContentType()).isEqualTo("application/json");
        assertThat(properties.getValue().getDeliveryMode()).isNull(); // transient; known issue Q8
        assertThat(new String(body.getValue(), StandardCharsets.UTF_8))
                .isEqualTo(MessageSerializer.serialize(message));
    }

    @Test
    void closeClosesChannelAndConnection() throws Exception {
        when(channel.isOpen()).thenReturn(true);
        when(connection.isOpen()).thenReturn(true);

        publisher.close();

        verify(channel).close();
        verify(connection).close();
    }
}
