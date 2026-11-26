package com.retiantonio.device_service.component;

import com.retiantonio.device_service.configuration.SynchronizationConfig;
import com.retiantonio.device_service.repository.SynchronizedUserRepository;
import com.retiantonio.device_service.service.AssignmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserSynchronizationListener {

    private final JsonMapper jsonMapper;
    private final SynchronizedUserRepository userRepository;
    private final AssignmentService assignmentService;

    @RabbitListener(queues = SynchronizationConfig.USER_SYNCHRONIZATION_QUEUE, concurrency = "1")
    @Transactional
    public void synchronizeUser(Message message) {
        UUID userId = readUserId(message);

        log.info("[{}] userId={}", message.getMessageProperties().getReceivedRoutingKey(), userId);

        switch (message.getMessageProperties().getReceivedRoutingKey()) {
            case "user.created" -> userRepository.remember(userId);
            case "user.deleted" -> {
                userRepository.deactivate(userId);
                assignmentService.unassignAllFrom(userId);
            }
            default -> throw new AmqpRejectAndDontRequeueException("Unknown user synchronization event.");
        }
    }

    private UUID readUserId(Message message) {
        try {
            UserEvent event = jsonMapper.readValue(message.getBody(), UserEvent.class);
            if (event != null && event.id() != null) {
                return event.id();
            }
        } catch (JacksonException e) {
            throw new AmqpRejectAndDontRequeueException("Invalid user synchronization event.", e);
        }
        throw new AmqpRejectAndDontRequeueException("Missing user ID in synchronization event.");
    }

    private record UserEvent(UUID id) {}
}
