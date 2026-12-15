package com.pawdoku.ws;

import com.pawdoku.service.GameService;
import com.pawdoku.web.Dtos.GameEvent;
import com.pawdoku.web.GameException;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

/**
 * Real-time channel at /ws/game?gameId=... The server pushes a GameEvent after every committed
 * change (cat placed, mistake, undo, pause, win, loss). A client may send the text "sync" at any
 * time to receive a fresh state (used to re-align the timer and after reconnecting).
 */
@Component
public class GameWebSocketHandler extends TextWebSocketHandler {
    static final String GAME_ID = "gameId";
    static final String PLAYER_ID = "playerId";

    private final GameSocketHub hub;
    private final GameService games;

    public GameWebSocketHandler(GameSocketHub hub, GameService games) {
        this.hub = hub;
        this.games = games;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        hub.register(gameId(session), session);
        sendSync(session);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        if ("sync".equals(message.getPayload().trim())) sendSync(session);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        hub.unregister(gameId(session), session);
    }

    private void sendSync(WebSocketSession session) {
        try {
            hub.sendTo(session, new GameEvent("SYNC", games.state(gameId(session), playerId(session))));
        } catch (GameException ignored) {
            // game vanished; nothing to sync
        }
    }

    private static String gameId(WebSocketSession s) { return (String) s.getAttributes().get(GAME_ID); }

    private static String playerId(WebSocketSession s) { return (String) s.getAttributes().get(PLAYER_ID); }
}
