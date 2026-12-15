package com.pawdoku.ws;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pawdoku.service.GameStateChanged;
import com.pawdoku.web.Dtos.GameEvent;
import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

/** Keeps track of open sockets per game and pushes committed state changes to them. */
@Component
public class GameSocketHub {
    private static final Logger log = LoggerFactory.getLogger(GameSocketHub.class);

    private final Map<String, Set<WebSocketSession>> byGame = new ConcurrentHashMap<>();
    private final ObjectMapper mapper;

    public GameSocketHub(ObjectMapper mapper) { this.mapper = mapper; }

    void register(String gameId, WebSocketSession session) {
        byGame.computeIfAbsent(gameId, k -> ConcurrentHashMap.newKeySet()).add(session);
    }

    void unregister(String gameId, WebSocketSession session) {
        Set<WebSocketSession> sessions = byGame.get(gameId);
        if (sessions == null) return;
        sessions.remove(session);
        if (sessions.isEmpty()) byGame.remove(gameId, sessions);
    }

    /** Sent only after the database transaction committed, so clients never see rolled-back state. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onStateChanged(GameStateChanged changed) {
        Set<WebSocketSession> sessions = byGame.get(changed.gameId());
        if (sessions == null) return;
        String json = toJson(changed.event());
        if (json == null) return;
        for (WebSocketSession session : sessions) send(session, json);
    }

    void sendTo(WebSocketSession session, GameEvent event) {
        String json = toJson(event);
        if (json != null) send(session, json);
    }

    private void send(WebSocketSession session, String json) {
        try {
            synchronized (session) { // WebSocketSession.sendMessage is not thread-safe
                if (session.isOpen()) session.sendMessage(new TextMessage(json));
            }
        } catch (IOException e) {
            log.debug("Dropping broken socket {}", session.getId());
            try {
                session.close(CloseStatus.SERVER_ERROR);
            } catch (IOException ignored) {
                // already gone
            }
        }
    }

    private String toJson(GameEvent event) {
        try {
            return mapper.writeValueAsString(event);
        } catch (JsonProcessingException e) {
            log.error("Could not serialise game event", e);
            return null;
        }
    }
}
