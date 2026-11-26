package com.retiantonio.device_service.component;

import com.retiantonio.device_service.configuration.SynchronizationConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
@RequiredArgsConstructor
public class SynchronizationPublisher {

    private static final int PUBLISH_BATCH_SIZE = 100;

    private final JdbcClient jdbcClient;
    private final JsonMapper jsonMapper;
    private final RabbitTemplate rabbitTemplate;
    private final TransactionTemplate transactionTemplate;

    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(String routingKey, Object payload) {
        jdbcClient.sql("""
                INSERT INTO synchronization_events (routing_key, payload)
                VALUES (:routingKey, :payload)
                """)
                .param("routingKey", routingKey)
                .param("payload", jsonMapper.writeValueAsString(payload))
                .update();
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void enqueueExistingRecords() {
        // Serialize the snapshot with source writes that flush before enqueueing.
        jdbcClient.sql("LOCK TABLE devices IN SHARE ROW EXCLUSIVE MODE").update();
        jdbcClient.sql("""
                INSERT INTO synchronization_events (routing_key, payload)
                SELECT 'device.updated', jsonb_build_object(
                    'id', id,
                    'name', name,
                    'description', description,
                    'maxEnergyConsumption', max_energy_consumption,
                    'ownerUserId', owner_user_id)::text
                FROM devices
                """).update();
    }

    @Scheduled(fixedDelay = 1000)
    public void publishPendingEvents() {
        for (int i = 0; i < PUBLISH_BATCH_SIZE; i++) {
            if (!Boolean.TRUE.equals(transactionTemplate.execute(status -> publishNextEvent()))) {
                return;
            }
        }
    }

    private boolean publishNextEvent() {
        return jdbcClient.sql("""
                SELECT id, routing_key, payload
                FROM synchronization_events
                ORDER BY id
                LIMIT 1 FOR UPDATE
                """)
                .query((row, index) -> new PendingEvent(
                        row.getLong("id"), row.getString("routing_key"), row.getString("payload")))
                .optional()
                .map(event -> {
                    publish(event);
                    jdbcClient.sql("DELETE FROM synchronization_events WHERE id = :id")
                            .param("id", event.id())
                            .update();
                    return true;
                })
                .orElse(false);
    }

    private void publish(PendingEvent event) {
        MessageProperties properties = new MessageProperties();
        properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        properties.setContentEncoding(StandardCharsets.UTF_8.name());
        properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        properties.setMessageId("device-service:" + event.id());

        Message message = new Message(event.payload().getBytes(StandardCharsets.UTF_8), properties);
        CorrelationData correlation = new CorrelationData(UUID.randomUUID().toString());
        rabbitTemplate.send(SynchronizationConfig.SYNCHRONIZATION_EXCHANGE,
                event.routingKey(), message, correlation);

        try {
            CorrelationData.Confirm confirmation = correlation.getFuture().get(5, TimeUnit.SECONDS);
            if (!confirmation.ack() || correlation.getReturned() != null) {
                throw new IllegalStateException("RabbitMQ did not accept " + event.routingKey());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Synchronization publisher interrupted", e);
        } catch (ExecutionException | TimeoutException e) {
            throw new IllegalStateException("Could not confirm " + event.routingKey(), e);
        }
    }

    private record PendingEvent(long id, String routingKey, String payload) {
    }
}
