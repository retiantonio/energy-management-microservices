package com.retiantonio.websocket_service.component;

import com.retiantonio.websocket_service.component.TokenVerifier.ConnectedUser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

// Open, logged-in connections. A user can have several (one per browser tab).
@Slf4j
@Component
public class SessionRegistry {

    private static final int SEND_TIME_LIMIT_MS = 5_000;
    private static final int BUFFER_LIMIT_BYTES = 512 * 1024;

    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();
    private final Map<String, ConnectedUser> users = new ConcurrentHashMap<>();

    public void add(WebSocketSession session, ConnectedUser user) {
        sessions.put(session.getId(),
                new ConcurrentWebSocketSessionDecorator(session, SEND_TIME_LIMIT_MS, BUFFER_LIMIT_BYTES));
        users.put(session.getId(), user);
    }

    public void remove(WebSocketSession session) {
        sessions.remove(session.getId());
        users.remove(session.getId());
    }

    public int sendToUser(String userId, String json) {
        return send(json, user -> user.userId().equals(userId));
    }

    public int sendToAdmins(String json) {
        return send(json, ConnectedUser::isAdmin);
    }

    public int sendToUserAndAdmins(String userId, String json) {
        return send(json, user -> user.isAdmin() || user.userId().equals(userId));
    }

    private int send(String json, Predicate<ConnectedUser> recipient) {
        int sent = 0;
        for (Map.Entry<String, ConnectedUser> entry : users.entrySet()) {
            WebSocketSession session = sessions.get(entry.getKey());
            if (session == null || !session.isOpen() || !recipient.test(entry.getValue())) {
                continue;
            }
            try {
                session.sendMessage(new TextMessage(json));
                sent++;
            } catch (IOException | IllegalStateException e) {
                log.warn("Could not send to session {}: {}", entry.getKey(), e.getMessage());
            }
        }
        return sent;
    }
}