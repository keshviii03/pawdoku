package com.pawdoku.web;

import com.pawdoku.service.PlayerService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/** Identifies the anonymous player from a cookie, creating a player (and cookie) on first visit. */
@Component
public class PlayerResolver {
    public static final String COOKIE_NAME = "pawdoku_pid";

    private final PlayerService players;

    public PlayerResolver(PlayerService players) { this.players = players; }

    public String resolve(HttpServletRequest request, HttpServletResponse response) {
        String presented = null;
        if (request.getCookies() != null) {
            for (Cookie c : request.getCookies()) {
                if (COOKIE_NAME.equals(c.getName())) presented = c.getValue();
            }
        }
        String id = players.ensurePlayer(presented);
        if (!id.equals(presented)) {
            ResponseCookie cookie = ResponseCookie.from(COOKIE_NAME, id)
                    .httpOnly(true).sameSite("Lax").path("/").maxAge(Duration.ofDays(730)).build();
            response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        }
        return id;
    }
}
