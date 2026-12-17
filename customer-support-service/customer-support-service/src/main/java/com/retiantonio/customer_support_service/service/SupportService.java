package com.retiantonio.customer_support_service.service;

import com.retiantonio.customer_support_service.component.ChatEventPublisher;
import com.retiantonio.customer_support_service.component.SupportRules;
import com.retiantonio.customer_support_service.component.SupportRules.Rule;
import com.retiantonio.customer_support_service.dto.response.ConversationSummary;
import com.retiantonio.customer_support_service.exception.ConversationNotFoundException;
import com.retiantonio.customer_support_service.model.ChatMessage;
import com.retiantonio.customer_support_service.model.SenderRole;
import com.retiantonio.customer_support_service.repository.ConversationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SupportService {

    static final String FORWARDED_ANSWER =
            "I don't have an answer for that, so I forwarded your message to an administrator. They will answer you here.";

    private final SupportRules rules;
    private final ConversationRepository conversationRepository;
    private final ChatEventPublisher publisher;

    // ---- POST section ------------------------------------------------------

    // A client writes: the message goes to the admins, and the bot answers if a rule matches.
    public List<ChatMessage> sendFromClient(UUID clientId, String text) {
        List<ChatMessage> sent = new ArrayList<>();
        Optional<Rule> rule = rules.match(text);
        boolean forward = rule.map(Rule::forwardToAdmin).orElse(true);

        sent.add(save(clientId, SenderRole.CLIENT, clientId, text.trim(), forward));
        String answer = rule.map(Rule::answer).orElse(FORWARDED_ANSWER);
        sent.add(save(clientId, SenderRole.BOT, null, answer, forward));
        return sent;
    }

    public ChatMessage sendFromAdmin(UUID adminId, UUID clientId, String text) {
        if (!conversationRepository.exists(clientId)) {
            throw new ConversationNotFoundException("No conversation with user " + clientId + ".");
        }
        return save(clientId, SenderRole.ADMIN, adminId, text.trim(), false);
    }

    // ---- GET section -------------------------------------------------------

    public List<ChatMessage> getMessages(UUID clientId) {
        return conversationRepository.findMessages(clientId);
    }

    public List<ConversationSummary> getConversations() {
        return conversationRepository.findUserIds().stream()
                .map(this::toSummary)
                .flatMap(Optional::stream)
                .sorted(Comparator.comparing((ConversationSummary s) -> s.lastMessage().sentAt()).reversed())
                .toList();
    }

    // ---- HELPERS section ---------------------------------------------------

    private ChatMessage save(UUID clientId, SenderRole role, UUID senderId, String text, boolean waitingForAdmin) {
        ChatMessage message = new ChatMessage(UUID.randomUUID(), clientId, role, senderId, text, Instant.now());
        conversationRepository.add(message, waitingForAdmin);
        publisher.publish(message);
        return message;
    }

    private Optional<ConversationSummary> toSummary(UUID userId) {
        List<ChatMessage> messages = conversationRepository.findMessages(userId);
        if (messages.isEmpty()) {
            return Optional.empty();
        }
        boolean waiting = conversationRepository.isWaitingForAdmin(userId).orElse(false);
        return Optional.of(new ConversationSummary(userId, messages.getLast(), messages.size(), waiting));
    }
}
