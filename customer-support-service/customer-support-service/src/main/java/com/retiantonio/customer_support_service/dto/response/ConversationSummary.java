package com.retiantonio.customer_support_service.dto.response;

import com.retiantonio.customer_support_service.model.ChatMessage;

import java.util.UUID;

public record ConversationSummary(
        UUID userId,
        ChatMessage lastMessage,
        int messageCount,
        boolean waitingForAdmin
) {}
