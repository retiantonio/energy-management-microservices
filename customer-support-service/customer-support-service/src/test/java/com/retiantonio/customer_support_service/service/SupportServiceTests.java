package com.retiantonio.customer_support_service.service;

import com.retiantonio.customer_support_service.component.ChatEventPublisher;
import com.retiantonio.customer_support_service.component.SupportRules;
import com.retiantonio.customer_support_service.exception.ConversationNotFoundException;
import com.retiantonio.customer_support_service.model.ChatMessage;
import com.retiantonio.customer_support_service.model.SenderRole;
import com.retiantonio.customer_support_service.repository.ConversationRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SupportServiceTests {

    private final ChatEventPublisher publisher = mock(ChatEventPublisher.class);
    private final ConversationRepository repository = new ConversationRepository();
    private final SupportService service = new SupportService(new SupportRules(), repository, publisher);

    private final UUID clientId = UUID.randomUUID();
    private final UUID adminId = UUID.randomUUID();

    @Test
    void answersKnownQuestionWithARule() {
        List<ChatMessage> sent = service.sendFromClient(clientId, "How can I see my consumption?");

        assertEquals(SenderRole.CLIENT, sent.get(0).senderRole());
        assertEquals(SenderRole.BOT, sent.get(1).senderRole());
        assertTrue(sent.get(1).text().contains("Consumption"));
        assertFalse(service.getConversations().getFirst().waitingForAdmin());
        verify(publisher, times(2)).publish(any());
    }

    @Test
    void forwardsUnknownQuestionToAnAdmin() {
        List<ChatMessage> sent = service.sendFromClient(clientId, "Why is the sky blue?");

        assertEquals(SupportService.FORWARDED_ANSWER, sent.get(1).text());
        assertTrue(service.getConversations().getFirst().waitingForAdmin());
    }

    @Test
    void adminAnswerReachesTheConversationAndClearsTheWaitingFlag() {
        service.sendFromClient(clientId, "Why is the sky blue?");

        ChatMessage answer = service.sendFromAdmin(adminId, clientId, "Rayleigh scattering :)");

        assertEquals(clientId, answer.conversationUserId());
        assertEquals(adminId, answer.senderId());
        assertEquals(3, service.getMessages(clientId).size());
        assertFalse(service.getConversations().getFirst().waitingForAdmin());
    }

    @Test
    void adminCannotWriteToAMissingConversation() {
        assertThrows(ConversationNotFoundException.class,
                () -> service.sendFromAdmin(adminId, UUID.randomUUID(), "Hello"));
    }
}
