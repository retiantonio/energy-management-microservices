package com.retiantonio.customer_support_service.repository;

import com.retiantonio.customer_support_service.model.ChatMessage;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Conversations kept in memory (one per client), so they survive page reloads
 * but not a restart of the service.
 */
@Repository
public class ConversationRepository {

    private static final int MAX_MESSAGES_PER_CONVERSATION = 200;

    private final Map<UUID, Conversation> conversations = new ConcurrentHashMap<>();

    public void add(ChatMessage message, boolean waitingForAdmin) {
        Conversation conversation = conversations.computeIfAbsent(message.conversationUserId(), id -> new Conversation());
        synchronized (conversation) {
            conversation.messages.add(message);
            if (conversation.messages.size() > MAX_MESSAGES_PER_CONVERSATION) {
                conversation.messages.removeFirst();
            }
            conversation.waitingForAdmin = waitingForAdmin;
        }
    }

    public List<ChatMessage> findMessages(UUID userId) {
        Conversation conversation = conversations.get(userId);
        if (conversation == null) {
            return List.of();
        }
        synchronized (conversation) {
            return List.copyOf(conversation.messages);
        }
    }

    public boolean exists(UUID userId) {
        return conversations.containsKey(userId);
    }

    public Optional<Boolean> isWaitingForAdmin(UUID userId) {
        Conversation conversation = conversations.get(userId);
        if (conversation == null) {
            return Optional.empty();
        }
        synchronized (conversation) {
            return Optional.of(conversation.waitingForAdmin);
        }
    }

    public List<UUID> findUserIds() {
        return List.copyOf(conversations.keySet());
    }

    private static final class Conversation {
        private final List<ChatMessage> messages = new ArrayList<>();
        private boolean waitingForAdmin;
    }
}
