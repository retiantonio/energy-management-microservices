package com.retiantonio.websocket_service.component;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class EventListenerTests {

    private final SessionRegistry registry = mock(SessionRegistry.class);
    private final EventListener listener = new EventListener(registry);

    @Test
    void sendsOverconsumptionAlertToTheDeviceOwner() {
        listener.onEvent(message("notification.overconsumption",
                "{\"userId\":\"u1\",\"deviceId\":\"d1\",\"consumptionKwh\":2.3}"));

        verify(registry).sendToUser(eq("u1"), argThat(json ->
                json.contains("\"type\":\"overconsumption\"") && json.contains("\"deviceId\":\"d1\"")));
    }

    @Test
    void sendsChatMessageToTheClientAndAdmins() {
        listener.onEvent(message("chat.message",
                "{\"conversationUserId\":\"u1\",\"senderRole\":\"ADMIN\",\"text\":\"Hi\"}"));

        verify(registry).sendToUserAndAdmins(eq("u1"), argThat(json -> json.contains("\"type\":\"chat\"")));
    }

    @Test
    void dropsBrokenEvents() {
        assertThrows(AmqpRejectAndDontRequeueException.class, () -> listener.onEvent(message("chat.message", "{}")));
        assertThrows(AmqpRejectAndDontRequeueException.class, () -> listener.onEvent(message("chat.message", "oops")));
        assertThrows(AmqpRejectAndDontRequeueException.class, () -> listener.onEvent(message("other.thing", "{}")));
        verifyNoInteractions(registry);
    }

    private static Message message(String routingKey, String json) {
        MessageProperties properties = new MessageProperties();
        properties.setReceivedRoutingKey(routingKey);
        return new Message(json.getBytes(StandardCharsets.UTF_8), properties);
    }
}
