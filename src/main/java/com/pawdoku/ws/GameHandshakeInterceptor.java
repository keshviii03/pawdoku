package com.pawdoku.ws;

import com.pawdoku.service.GameService;
import com.pawdoku.web.PlayerResolver;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

/** Only the owner of a game (identified by the player cookie) may open its socket. */
@Component
public class GameHandshakeInterceptor implements HandshakeInterceptor {
    private final GameService games;

    public GameHandshakeInterceptor(GameService games) { this.games = games; }

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler,
                                   Map<String, Object> attributes) {
        String gameId = UriComponentsBuilder.fromUri(request.getURI()).build().getQueryParams().getFirst("gameId");
        String playerId = readPlayerCookie(request);
        if (gameId == null || playerId == null || !games.owns(gameId, playerId)) {
            response.setStatusCode(HttpStatus.FORBIDDEN);
            return false;
        }
        attributes.put(GameWebSocketHandler.GAME_ID, gameId);
        attributes.put(GameWebSocketHandler.PLAYER_ID, playerId);
        return true;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler,
                               Exception exception) { }

    private static String readPlayerCookie(ServerHttpRequest request) {
        String header = request.getHeaders().getFirst(HttpHeaders.COOKIE);
        if (header == null) return null;
        for (String part : header.split(";")) {
            String[] kv = part.trim().split("=", 2);
            if (kv.length == 2 && PlayerResolver.COOKIE_NAME.equals(kv[0])) return kv[1];
        }
        return null;
    }
}
