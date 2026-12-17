package com.retiantonio.websocket_service.component;

import com.retiantonio.websocket_service.configuration.RabbitConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.nio.charset.StandardCharsets;

/**
 * Turns RabbitMQ events into WebSocket messages:
 *  notification.overconsumption -> {"type":"overconsumption","data":{...}} to the device owner
 *  chat.message                 -> {"type":"chat","data":{...}} to the client of that conversation and to all admins
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EventListener {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final SessionRegistry registry;

    @RabbitListener(queues = RabbitConfig.EVENTS_QUEUE)
    public void onEvent(Message message) {
        String routingKey = message.getMessageProperties().getReceivedRoutingKey();
        JsonNode data = read(message);

        switch (routingKey) {
            case "notification.overconsumption" -> {
                String userId = requireText(data, "userId");
                int sent = registry.sendToUser(userId, envelope("overconsumption", data));
                log.info("Overconsumption alert for userId={} deviceId={} delivered to {} session(s)",
                        userId, data.path("deviceId").asString(), sent);
            }
            case "chat.message" -> {
                String conversationUserId = requireText(data, "conversationUserId");
                int sent = registry.sendToUserAndAdmins(conversationUserId, envelope("chat", data));
                log.info("Chat message from {} in conversation {} delivered to {} session(s)",
                        data.path("senderRole").asString(), conversationUserId, sent);
            }
            default -> throw new AmqpRejectAndDontRequeueException("Unknown event " + routingKey);
        }
    }

    private JsonNode read(Message message) {
        try {
            return jsonMapper.readTree(new String(message.getBody(), StandardCharsets.UTF_8));
        } catch (JacksonException e) {
            throw new AmqpRejectAndDontRequeueException("Invalid JSON event.", e);
        }
    }

    private static String requireText(JsonNode data, String field) {
        JsonNode value = data.get(field);
        if (value == null || !value.isString() || value.asString().isBlank()) {
            throw new AmqpRejectAndDontRequeueException("Event is missing " + field + ".");
        }
        return value.asString();
    }

    private String envelope(String type, JsonNode data) {
        ObjectNode envelope = jsonMapper.createObjectNode();
        envelope.put("type", type);
        envelope.set("data", data);
        return jsonMapper.writeValueAsString(envelope);
    }
}
