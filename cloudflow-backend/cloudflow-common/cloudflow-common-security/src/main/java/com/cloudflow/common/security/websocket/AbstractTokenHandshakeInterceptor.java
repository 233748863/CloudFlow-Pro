package com.cloudflow.common.security.websocket;

import com.cloudflow.common.core.security.LoginSessionPrincipal;
import com.cloudflow.common.security.cookie.AuthCookieSupport;
import com.cloudflow.common.security.core.TokenService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.util.StringUtils;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;

/**
 * WebSocket 握手鉴权模板。
 *
 * 按请求头、URL token 参数、HttpOnly Cookie 的顺序解析 Token 并校验强类型会话主体。
 */
public abstract class AbstractTokenHandshakeInterceptor implements HandshakeInterceptor {

    protected final Logger log = LoggerFactory.getLogger(getClass());

    protected final TokenService tokenService;

    protected AbstractTokenHandshakeInterceptor(TokenService tokenService) {
        this.tokenService = tokenService;
    }

    protected abstract String moduleName();

    protected boolean onAuthenticated(ServletServerHttpRequest servletRequest,
                                      ServerHttpResponse response,
                                      Map<String, Object> attributes,
                                      Long userId,
                                      LoginSessionPrincipal principal) {
        return true;
    }

    @Override
    public final boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                         WebSocketHandler wsHandler, Map<String, Object> attributes) {
        if (!(request instanceof ServletServerHttpRequest servletRequest)) {
            response.setStatusCode(HttpStatus.BAD_REQUEST);
            return false;
        }

        String forgedUserId = servletRequest.getServletRequest().getParameter("userId");
        if (StringUtils.hasText(forgedUserId)) {
            log.warn("{} 握手失败: 禁止携带 userId 参数", moduleName());
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }

        String token = AuthCookieSupport.resolveRawToken(servletRequest.getServletRequest());
        if (!StringUtils.hasText(token)) {
            log.warn("{} 握手失败: 缺少 token", moduleName());
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }

        LoginSessionPrincipal principal = tokenService.verifyToken(token);
        if (principal == null) {
            log.warn("{} 握手失败: token 无效或已过期", moduleName());
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }

        Long userId = principal.getUserId();
        if (userId == null) {
            log.warn("{} 握手失败: token 中缺少有效 userId", moduleName());
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }

        attributes.put("userId", userId);

        if (!onAuthenticated(servletRequest, response, attributes, userId, principal)) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }

        return true;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
        if (exception != null) {
            log.warn("{} 握手后异常: {}", moduleName(), exception.getMessage());
        }
    }
}
