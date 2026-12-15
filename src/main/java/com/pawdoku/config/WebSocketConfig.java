package com.pawdoku.config;

import com.pawdoku.ws.GameHandshakeInterceptor;
import com.pawdoku.ws.GameWebSocketHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {
    private final GameWebSocketHandler handler;
    private final GameHandshakeInterceptor interceptor;

    public WebSocketConfig(GameWebSocketHandler handler, GameHandshakeInterceptor interceptor) {
        this.handler = handler;
        this.interceptor = interceptor;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        // No allowed-origins override: Spring's default only accepts same-origin browsers.
        registry.addHandler(handler, "/ws/game").addInterceptors(interceptor);
    }
}
