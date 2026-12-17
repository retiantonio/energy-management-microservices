package com.retiantonio.load_balancer_service.component;

import com.retiantonio.load_balancer_service.configuration.RabbitConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Component
@RequiredArgsConstructor
public class MeasurementRouter {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final ConsistentHashRing hashRing;
    private final RabbitTemplate rabbitTemplate;

    // The only consumer of the device data queue; the message is forwarded unchanged.
    @RabbitListener(queues = RabbitConfig.MEASUREMENTS_QUEUE)
    public void route(Message message) {
        String deviceId = readDeviceId(message);
        String ingestQueue = RabbitConfig.INGEST_QUEUE_PREFIX + hashRing.replicaFor(deviceId);

        rabbitTemplate.send("", ingestQueue, message);
        log.info("Routed measurement deviceId={} -> {}", deviceId, ingestQueue);
    }

    private String readDeviceId(Message message) {
        try {
            JsonNode deviceId = jsonMapper.readTree(message.getBody()).get("device_id");
            if (deviceId != null && deviceId.isString() && !deviceId.asString().isBlank()) {
                return deviceId.asString();
            }
        } catch (JacksonException e) {
            log.warn("Dropped a message that is not valid JSON.");
            throw new AmqpRejectAndDontRequeueException("Invalid JSON.", e);
        }
        log.warn("Dropped a measurement without device_id.");
        throw new AmqpRejectAndDontRequeueException("Missing device_id.");
    }
}
