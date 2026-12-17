package com.retiantonio.websocket_service.component;

import com.retiantonio.websocket_service.component.TokenVerifier.ConnectedUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * The browser opens /ws and must send {"type":"auth","token":"<JWT>"} as its first message.
 * Until then it receives nothing; without a valid token in 10 seconds the connection is closed.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RealtimeWebSocketHandler extends TextWebSocketHandler {

    private static final String USER_ATTRIBUTE = "user";
    private static final long AUTH_TIMEOUT_SECONDS = 10;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor();
    private final TokenVerifier tokenVerifier;
    private final SessionRegistry registry;

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        timer.schedule(() -> {
            if (session.isOpen() && !session.getAttributes().containsKey(USER_ATTRIBUTE)) {
                close(session, CloseStatus.POLICY_VIOLATION.withReason("Authentication timeout"));
            }
        }, AUTH_TIMEOUT_SECONDS, TimeUnit.SECONDS);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws IOException {
        if (session.getAttributes().containsKey(USER_ATTRIBUTE)) {
            return;
        }

        ConnectedUser user = readToken(message.getPayload())
                .flatMap(tokenVerifier::verify)
                .orElse(null);
        if (user == null) {
            close(session, CloseStatus.POLICY_VIOLATION.withReason("Invalid token"));
            return;
        }

        session.getAttributes().put(USER_ATTRIBUTE, user);
        registry.add(session, user);
        session.sendMessage(new TextMessage("{\"type\":\"ready\"}"));
        log.info("WebSocket connected userId={} role={}", user.userId(), user.role());
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        registry.remove(session);
    }

    private Optional<String> readToken(String payload) {
        try {
            JsonNode json = jsonMapper.readTree(payload);
            JsonNode token = json.get("token");
            if ("auth".equals(json.path("type").asString()) && token != null && token.isString()) {
                return Optional.of(token.asString());
            }
        } catch (JacksonException ignored) {
            // treated like a missing token
        }
        return Optional.empty();
    }

    private void close(WebSocketSession session, CloseStatus status) {
        try {
            session.close(status);
        } catch (IOException e) {
            log.debug("Closing session {} failed", session.getId(), e);
        }
    }
}
