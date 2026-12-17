package com.retiantonio.customer_support_service.component;

import com.retiantonio.customer_support_service.configuration.RabbitConfig;
import com.retiantonio.customer_support_service.model.ChatMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ChatEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public void publish(ChatMessage message) {
        try {
            rabbitTemplate.convertAndSend(RabbitConfig.NOTIFICATION_EXCHANGE, "chat.message", message);
            log.info("Sent chat message {} from {} in conversation {}",
                    message.id(), message.senderRole(), message.conversationUserId());
        } catch (AmqpException e) {
            log.warn("Could not send chat message {} to RabbitMQ: {}", message.id(), e.getMessage());
        }
    }
}
