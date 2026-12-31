package com.cloudflow.workflow.config;

import com.cloudflow.common.core.security.LoginSessionPrincipal;
import com.cloudflow.common.security.cookie.AuthCookieSupport;
import com.cloudflow.common.security.core.TokenService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

/**
 * WebSocket 握手鉴权拦截器（优先校验 HttpOnly Cookie，兼容首帧 AUTH）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuthHandshakeInterceptor implements HandshakeInterceptor {

    private final TokenService tokenService;

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        if (!(request instanceof ServletServerHttpRequest servletRequest)) {
            attributes.put("needFirstFrameAuth", Boolean.TRUE);
            attributes.put("handshakeTime", System.currentTimeMillis());
            return true;
        }
        String forgedUserId = servletRequest.getServletRequest().getParameter("userId");
        if (StringUtils.hasText(forgedUserId)) {
            log.warn("[WS] 握手拒绝：禁止携带 userId 查询参数");
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
        String token = AuthCookieSupport.resolveRawToken(servletRequest.getServletRequest());
        if (StringUtils.hasText(token)) {
            LoginSessionPrincipal principal = tokenService.verifyToken(token);
            Long userId = principal != null ? principal.getUserId() : null;
            if (userId == null) {
                log.warn("[WS] 握手 Cookie Token 校验失败");
                response.setStatusCode(HttpStatus.UNAUTHORIZED);
                return false;
            }
            attributes.put("userId", userId);
            attributes.put("handshakeAuthenticated", Boolean.TRUE);
            attributes.put("handshakeTime", System.currentTimeMillis());
            return true;
        }
        attributes.put("needFirstFrameAuth", Boolean.TRUE);
        attributes.put("handshakeTime", System.currentTimeMillis());
        return true;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
        if (exception != null) {
            log.error("[WS] 握手后异常: {}", exception.getMessage());
        }
    }
}
