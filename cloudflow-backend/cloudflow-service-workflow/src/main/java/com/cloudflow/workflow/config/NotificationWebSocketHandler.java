package com.cloudflow.workflow.config;

import com.cloudflow.common.core.security.LoginSessionPrincipal;
import com.cloudflow.common.redis.core.SysConfigHelper;
import com.cloudflow.common.security.core.TokenService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * WebSocket 通知通道。
 */
@Component
public class NotificationWebSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(NotificationWebSocketHandler.class);

    private static final long DEFAULT_AUTH_TIMEOUT_MS = 5000L;
    private static final String MSG_AUTH_OK = "{\"type\":\"AUTH_OK\"}";
    private static final String MSG_AUTH_FAIL = "{\"type\":\"AUTH_FAIL\"}";

    private final Map<Long, Map<String, WebSocketSession>> userSessions = new ConcurrentHashMap<>();
    private final Map<String, Boolean> authenticated = new ConcurrentHashMap<>();

    @Autowired
    private ObjectMapper objectMapper;

    private final ScheduledExecutorService authTimer = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "ws-auth-timeout");
        t.setDaemon(true);
        return t;
    });

    @Autowired
    private TokenService tokenService;

    @Autowired
    private SysConfigHelper sysConfigHelper;

    private long authTimeoutMs() {
        return sysConfigHelper.getConfigLong("sys.workflow.notification.authTimeoutMs", DEFAULT_AUTH_TIMEOUT_MS);
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        String sid = session.getId();
        Long handshakeUserId = toLong(session.getAttributes().get("userId"));
        if (handshakeUserId != null && Boolean.TRUE.equals(session.getAttributes().get("handshakeAuthenticated"))) {
            registerAuthenticatedSession(session, handshakeUserId);
            return;
        }

        authenticated.put(sid, Boolean.FALSE);
        authTimer.schedule(() -> {
            if (Boolean.FALSE.equals(authenticated.get(sid))) {
                closeQuietly(session, CloseStatus.POLICY_VIOLATION.withReason("AUTH_TIMEOUT"));
            }
        }, authTimeoutMs(), TimeUnit.MILLISECONDS);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        String sid = session.getId();
        JsonNode root;
        try {
            root = objectMapper.readTree(message.getPayload());
        } catch (IOException e) {
            log.debug("[WS] 消息解析失败 sid={} err={}", sid, e.getMessage());
            closeQuietly(session, CloseStatus.BAD_DATA.withReason("INVALID_JSON"));
            return;
        }
        String type = root.path("type").asText();

        if (!Boolean.TRUE.equals(authenticated.get(sid))) {
            if (!"AUTH".equals(type)) {
                closeQuietly(session, CloseStatus.POLICY_VIOLATION.withReason("NOT_AUTHENTICATED"));
                return;
            }
            String token = root.path("token").asText("");
            if (token.isBlank()) {
                sendQuietly(session, MSG_AUTH_FAIL);
                closeQuietly(session, CloseStatus.NOT_ACCEPTABLE);
                return;
            }
            LoginSessionPrincipal principal;
            try {
                principal = tokenService.verifyToken(token);
            } catch (Exception e) {
                log.warn("[WS] token 校验异常 sid={} err={}", sid, e.getMessage());
                principal = null;
            }
            Long userId = principal != null ? principal.getUserId() : null;
            if (userId == null) {
                sendQuietly(session, MSG_AUTH_FAIL);
                closeQuietly(session, CloseStatus.NOT_ACCEPTABLE);
                return;
            }
            registerAuthenticatedSession(session, userId);
            return;
        }

        log.debug("[WS] 收到业务消息 sid={} type={}", sid, type);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        authenticated.remove(session.getId());
        Long userId = toLong(session.getAttributes().get("userId"));
        if (userId != null) {
            userSessions.computeIfPresent(userId, (key, sessions) -> {
                sessions.remove(session.getId(), session);
                return sessions.isEmpty() ? null : sessions;
            });
        }
    }

    public void sendMessage(Long userId, Object message) {
        if (userId == null) {
            return;
        }
        Map<String, WebSocketSession> sessions = userSessions.get(userId);
        if (sessions == null || sessions.isEmpty()) {
            return;
        }
        String json;
        try {
            json = objectMapper.writeValueAsString(message);
        } catch (IOException e) {
            log.warn("[WS] 消息序列化失败: userId={}, error={}", userId, e.getMessage());
            return;
        }
        for (WebSocketSession session : sessions.values()) {
            try {
                synchronized (session) {
                    if (session.isOpen()) {
                        session.sendMessage(new TextMessage(json));
                    }
                }
            } catch (IOException | IllegalStateException e) {
                log.warn("[WS] 发送消息失败: userId={}, sid={}, error={}",
                        userId, session.getId(), e.getMessage());
            }
        }
    }

    public void sendTopicMessage(Long userId, String topic, Object payload) {
        if (userId == null) {
            return;
        }
        Map<String, Object> envelope = new HashMap<>();
        envelope.put("topic", topic);
        envelope.put("payload", payload);
        sendMessage(userId, envelope);
    }

    private void registerAuthenticatedSession(WebSocketSession session, Long userId) {
        synchronized (session) {
            session.getAttributes().put("userId", userId);
            authenticated.put(session.getId(), Boolean.TRUE);
            userSessions.compute(userId, (key, sessions) -> {
                Map<String, WebSocketSession> active = sessions == null ? new ConcurrentHashMap<>() : sessions;
                active.put(session.getId(), session);
                return active;
            });
            sendQuietly(session, MSG_AUTH_OK);
        }
    }

    private Long toLong(Object value) {
        if (value instanceof Long longValue) {
            return longValue;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value == null) {
            return null;
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private void sendQuietly(WebSocketSession session, String payload) {
        try {
            synchronized (session) {
                if (session.isOpen()) {
                    session.sendMessage(new TextMessage(payload));
                }
            }
        } catch (IOException ignored) {
        }
    }

    private void closeQuietly(WebSocketSession session, CloseStatus status) {
        try {
            if (session.isOpen()) {
                session.close(status);
            }
        } catch (IOException ignored) {
        }
    }

    @PreDestroy
    public void shutdown() {
        authTimer.shutdownNow();
    }
}
