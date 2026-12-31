package com.cloudflow.workflow.config;

import java.util.Arrays;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * 全站 WebSocket 推送网关配置（严格使用 Nacos/环境变量白名单域名，禁止通配符放开跨域）。
 */
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final NotificationWebSocketHandler notificationWebSocketHandler;
    private final AuthHandshakeInterceptor authHandshakeInterceptor;
    private final String[] allowedOriginPatterns;

    public WebSocketConfig(
            NotificationWebSocketHandler notificationWebSocketHandler,
            AuthHandshakeInterceptor authHandshakeInterceptor,
            @Value("${cloudflow.ws.allowed-origins:http://localhost:3000,http://localhost:5173,http://127.0.0.1:3000,http://127.0.0.1:5173,http://192.168.1.173:18080,http://tauri.localhost}")
            String allowedOrigins) {
        this.notificationWebSocketHandler = notificationWebSocketHandler;
        this.authHandshakeInterceptor = authHandshakeInterceptor;
        this.allowedOriginPatterns = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(item -> !item.isEmpty())
                .toArray(String[]::new);
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(notificationWebSocketHandler, "/ws/notifications")
                .addInterceptors(authHandshakeInterceptor)
                .setAllowedOriginPatterns(allowedOriginPatterns);
    }
}
