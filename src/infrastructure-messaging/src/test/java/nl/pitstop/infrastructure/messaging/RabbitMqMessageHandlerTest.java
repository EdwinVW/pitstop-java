package nl.pitstop.infrastructure.messaging;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.BuiltinExchangeType;
import com.rabbitmq.client.CancelCallback;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import com.rabbitmq.client.DeliverCallback;
import com.rabbitmq.client.Delivery;
import com.rabbitmq.client.Envelope;
import com.rabbitmq.client.impl.LongStringHelper;
import nl.pitstop.infrastructure.messaging.configuration.InvalidConfigurationException;
import nl.pitstop.infrastructure.messaging.configuration.RabbitMqSettings;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class RabbitMqMessageHandlerTest {

    private static final String BODY = "{\"messageType\":\"DayHasPassed\"}";

    private final RabbitMqSettings settings =
            new RabbitMqSettings("localhost", null, null, "rabbitmquser", "secret", "Pitstop", "Auditlog", null);
    private final ConnectionFactory connectionFactory = mock(ConnectionFactory.class);
    private final Connection connection = mock(Connection.class);
    private final Channel channel = mock(Channel.class);
    private final MessageHandlerCallback callback = mock(MessageHandlerCallback.class);
    private RabbitMqMessageHandler handler;

    @BeforeEach
    void setUp() throws Exception {
        when(connectionFactory.newConnection()).thenReturn(connection);
        when(connection.createChannel()).thenReturn(channel);
        when(channel.basicConsume(eq("Auditlog"), eq(false), any(DeliverCallback.class), any(CancelCallback.class)))
                .thenReturn("consumer-1");
        handler = new RabbitMqMessageHandler(settings, connectionFactory);
    }

    @Test
    void startDeclaresTopologyAndConsumesWithManualAck() throws Exception {
        handler.start(callback);

        verify(connectionFactory).setHost("localhost");
        verify(connectionFactory).setVirtualHost("/");
        verify(connectionFactory).setPort(5672);
        verify(channel).exchangeDeclare("Pitstop", BuiltinExchangeType.FANOUT, true, false, null);
        verify(channel).queueDeclare("Auditlog", true, false, false, null);
        verify(channel).queueBind("Auditlog", "Pitstop", "");
        verify(channel).basicConsume(eq("Auditlog"), eq(false), any(DeliverCallback.class), any(CancelCallback.class));
        verify(channel, never()).basicQos(anyInt());
    }

    @Test
    void acksMessageWhenCallbackReturnsTrue() throws Exception {
        when(callback.handleMessage("DayHasPassed", BODY)).thenReturn(true);
        DeliverCallback deliverCallback = startAndCaptureDeliverCallback();

        deliverCallback.handle("consumer-1", delivery(7L, "DayHasPassed"));

        verify(channel).basicAck(7L, false);
    }

    @Test
    void neitherAcksNorNacksWhenCallbackReturnsFalse() throws Exception {
        when(callback.handleMessage("DayHasPassed", BODY)).thenReturn(false);
        DeliverCallback deliverCallback = startAndCaptureDeliverCallback();

        deliverCallback.handle("consumer-1", delivery(7L, "DayHasPassed"));

        // Known issue: a callback that returns false leaves the message neither acked nor nacked.
        verifyNoAckNackOrReject();
    }

    @Test
    void doesNotAckWhenCallbackThrowsAndKeepsHandlingNextMessages() throws Exception {
        when(callback.handleMessage("DayHasPassed", BODY))
                .thenThrow(new IllegalStateException("database down"))
                .thenReturn(true);
        DeliverCallback deliverCallback = startAndCaptureDeliverCallback();

        // The exception must not escape: the Java client would close the channel.
        deliverCallback.handle("consumer-1", delivery(7L, "DayHasPassed"));
        deliverCallback.handle("consumer-1", delivery(8L, "DayHasPassed"));

        verify(channel, never()).basicAck(eq(7L), anyBoolean());
        verify(channel).basicAck(8L, false);
        verify(channel, never()).close();
    }

    @Test
    void readsMessageTypeHeaderPublishedAsLongString() throws Exception {
        when(callback.handleMessage("MaintenanceJobPlanned", BODY)).thenReturn(true);
        DeliverCallback deliverCallback = startAndCaptureDeliverCallback();

        deliverCallback.handle("consumer-1",
                delivery(9L, LongStringHelper.asLongString("MaintenanceJobPlanned")));

        verify(channel).basicAck(9L, false);
    }

    @Test
    void doesNotCallCallbackOrAckWhenMessageTypeHeaderIsMissing() throws Exception {
        DeliverCallback deliverCallback = startAndCaptureDeliverCallback();
        AMQP.BasicProperties noHeaders = new AMQP.BasicProperties.Builder().build();

        deliverCallback.handle("consumer-1", new Delivery(new Envelope(10L, false, "Pitstop", ""), noHeaders,
                BODY.getBytes(StandardCharsets.UTF_8)));

        verifyNoInteractions(callback);
        verifyNoAckNackOrReject();
    }

    @Test
    void stopCancelsConsumerAndClosesChannelAndConnection() throws Exception {
        handler.start(callback);

        handler.stop();

        verify(channel).basicCancel("consumer-1");
        verify(channel).close(200, "Goodbye");
        verify(connection).close();
    }

    @Test
    void stopBeforeStartDoesNothing() {
        handler.stop();

        verifyNoInteractions(connection, channel);
    }

    @Test
    void constructorRejectsSettingsWithoutQueue() {
        RabbitMqSettings noQueue = new RabbitMqSettings("localhost", null, null, "u", "p", "Pitstop", null, null);

        assertThatThrownBy(() -> new RabbitMqMessageHandler(noQueue, connectionFactory))
                .isInstanceOf(InvalidConfigurationException.class)
                .hasMessageContaining("'queue'");
    }

    private DeliverCallback startAndCaptureDeliverCallback() throws Exception {
        handler.start(callback);
        ArgumentCaptor<DeliverCallback> captor = ArgumentCaptor.forClass(DeliverCallback.class);
        verify(channel).basicConsume(eq("Auditlog"), eq(false), captor.capture(), any(CancelCallback.class));
        return captor.getValue();
    }

    private static Delivery delivery(long deliveryTag, Object messageTypeHeader) {
        AMQP.BasicProperties properties = new AMQP.BasicProperties.Builder()
                .headers(Map.of("MessageType", messageTypeHeader))
                .build();
        return new Delivery(new Envelope(deliveryTag, false, "Pitstop", ""), properties,
                BODY.getBytes(StandardCharsets.UTF_8));
    }

    private void verifyNoAckNackOrReject() throws Exception {
        verify(channel, never()).basicAck(anyLong(), anyBoolean());
        verify(channel, never()).basicNack(anyLong(), anyBoolean(), anyBoolean());
        verify(channel, never()).basicReject(anyLong(), anyBoolean());
    }
}
