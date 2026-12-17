package com.retiantonio.customer_support_service.model;

import java.time.Instant;
import java.util.UUID;

// conversationUserId: the client the conversation belongs to. senderId is null for BOT messages.
public record ChatMessage(
        UUID id,
        UUID conversationUserId,
        SenderRole senderRole,
        UUID senderId,
        String text,
        Instant sentAt
) {}
