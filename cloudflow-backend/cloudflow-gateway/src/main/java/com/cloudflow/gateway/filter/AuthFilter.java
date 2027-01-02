package com.cloudflow.gateway.filter;

import com.cloudflow.common.core.constant.SecurityConstants;
import com.cloudflow.common.core.security.LoginSessionPrincipal;
import com.cloudflow.common.core.utils.LogSanitizer;
import com.cloudflow.common.security.cookie.AuthCookieConstants;
import com.cloudflow.common.security.im.ImLoginPaths;
import com.cloudflow.common.security.oauth2.OAuthPaths;
import com.cloudflow.common.security.portal.PortalPaths;
import com.cloudflow.gateway.config.GatewayAuthProperties;
import com.cloudflow.gateway.reactive.ReactiveSessionVerifier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpCookie;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * 网关纯响应式认证过滤器（order = -100）。
 *
 * <p>位于 {@link com.cloudflow.gateway.acl.IpAclFilter} (-175) 与 {@link CookieCsrfFilter} (-110) 之后、
 * {@link com.cloudflow.gateway.acl.BlacklistFilter} (-90) 与
 * {@link com.cloudflow.gateway.ratelimit.DynamicRateLimitFilter} (-80) 之前。</p>
 *
 * <ul>
 *   <li>通过 {@link ReactiveSessionVerifier} 非阻塞校验 Token，零阻塞 Redis IO。</li>
 *   <li>将验签后的可信 {@code userId}/{@code tenantId} 写入 {@link ServerWebExchange#getAttributes()}，
 *       供后置用户黑名单与租户/用户限流过滤器安全消费。</li>
 *   <li>清理客户端伪造的 {@code X-User-*}、{@code X-Auth-Token}、{@code X-Inner-Call} 等敏感头。</li>
 * </ul>
 */
@Component
public class AuthFilter implements GlobalFilter, Ordered {

    /** 租户停用/过期时返回的业务码（前端拦截到该码强制登出） */
    public static final int TENANT_DISABLED_CODE = 4030;

    /** 网关验签后的可信用户 ID 上下文属性键 */
    public static final String VERIFIED_USER_ID = AuthFilter.class.getName() + ".verifiedUserId";

    /** 网关验签后的可信租户 ID 上下文属性键 */
    public static final String VERIFIED_TENANT_ID = AuthFilter.class.getName() + ".verifiedTenantId";

    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    @Autowired
    private ReactiveSessionVerifier sessionVerifier;

    @Autowired
    private GatewayAuthProperties authProperties;

    @Autowired
    private TenantStatusChecker tenantStatusChecker;

    @Autowired
    private PortalGatewayAccess portalGatewayAccess;

    @Autowired
    private OAuthGatewayAccess oauthGatewayAccess;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        String method = request.getMethod() == null ? "" : request.getMethod().name();

        if (ImLoginPaths.publicEndpoint(method, path)) {
            return chain.filter(exchange);
        }
        if (OAuthPaths.offloaded(path)) {
            return oauthGatewayAccess.filter(exchange, chain);
        }
        if (PortalPaths.portal(path) || path.equals("/auth/portal") || path.startsWith("/auth/portal/")) {
            return portalGatewayAccess.filter(exchange, chain);
        }

        List<String> whiteList = authProperties.effectiveWhitelist();
        for (String url : whiteList) {
            if (pathMatcher.match(url, path)) {
                return chain.filter(exchange);
            }
        }

        String rawToken = resolveRawToken(exchange);
        if (!StringUtils.hasText(rawToken)) {
            return unauthorized(exchange);
        }

        return sessionVerifier.verifyToken(rawToken)
                .map(Optional::of)
                .defaultIfEmpty(Optional.empty())
                .flatMap(optional -> optional
                        .map(principal -> authenticated(exchange, chain, rawToken, principal))
                        .orElseGet(() -> unauthorized(exchange)));
    }

    private Mono<Void> authenticated(ServerWebExchange exchange,
                                     GatewayFilterChain chain,
                                     String rawToken,
                                     LoginSessionPrincipal principal) {
        String path = exchange.getRequest().getURI().getPath();
        if (hasAuthCookie(exchange) && !mutatesAuthCookie(path)) {
            refreshAuthCookies(exchange, rawToken);
        }

        Long tenantId = principal.getTenantId();
        String tenantIdStr = tenantId == null ? null : String.valueOf(tenantId);
        Long userId = principal.getUserId();
        if (userId != null) {
            exchange.getAttributes().put(VERIFIED_USER_ID, String.valueOf(userId));
        }
        if (tenantIdStr != null) {
            exchange.getAttributes().put(VERIFIED_TENANT_ID, tenantIdStr);
        }

        exchange.getAttributes().put(TraceGlobalFilter.IDENTITY, new TraceGlobalFilter.Identity(
                tenantId == null ? 0L : tenantId,
                LogSanitizer.limit(principal.getUsername(), 64)));

        return tenantStatusChecker.checkAccess(tenantId)
                .flatMap(accessState -> {
                    if (accessState == null || !accessState.available()) {
                        return tenantDisabled(exchange);
                    }
                    if (accessState.readOnly()) {
                        exchange.getResponse().getHeaders().set("X-Tenant-Access-Mode", "READ_ONLY");
                        if (isMutatingMethod(exchange.getRequest().getMethod()) && !isReadOnlyAllowedWritePath(path)) {
                            return tenantReadOnlyBlocked(exchange);
                        }
                    }
                    ServerHttpRequest mutableReq = exchange.getRequest().mutate()
                            .headers(headers -> {
                                headers.set("Authorization", "Bearer " + rawToken);
                                headers.remove("X-Auth-Token");
                                headers.remove("X-User-Id");
                                headers.remove("X-User-Name");
                                headers.remove("X-User-Roles");
                                headers.remove("X-User-Dept-Name");
                                headers.remove("X-User-Tenant-Id");
                                headers.remove(SecurityConstants.INNER_CALL_HEADER);
                                headers.remove(SecurityConstants.FROM_SERVICE_HEADER);
                                if (tenantIdStr != null) {
                                    headers.set(SecurityConstants.TENANT_ID_HEADER, tenantIdStr);
                                } else {
                                    headers.remove(SecurityConstants.TENANT_ID_HEADER);
                                }
                            })
                            .build();
                    return chain.filter(exchange.mutate().request(mutableReq).build());
                });
    }

    private boolean isMutatingMethod(org.springframework.http.HttpMethod method) {
        if (method == null) {
            return false;
        }
        String name = method.name();
        return "POST".equals(name) || "PUT".equals(name) || "PATCH".equals(name) || "DELETE".equals(name);
    }

    private boolean isReadOnlyAllowedWritePath(String path) {
        if (!StringUtils.hasText(path)) {
            return false;
        }
        return "/auth/logout".equals(path)
                || "/auth/switchTenant".equals(path)
                || "/auth/refresh-token".equals(path);
    }

    private Mono<Void> tenantReadOnlyBlocked(ServerWebExchange exchange) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.FORBIDDEN);
        response.getHeaders().setContentType(new MediaType("application", "json", StandardCharsets.UTF_8));
        String body = "{\"code\":40302,\"msg\":\"企业订阅已到期，当前处于只读宽限期，仅允许查看与导出数据，请联系运营续费\"}";
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    private Mono<Void> tenantDisabled(ServerWebExchange exchange) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.FORBIDDEN);
        response.getHeaders().setContentType(new MediaType("application", "json", StandardCharsets.UTF_8));
        String body = "{\"code\":" + TENANT_DISABLED_CODE + ",\"msg\":\"租户已停用或已过期，请联系运营\"}";
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(new MediaType("application", "json", StandardCharsets.UTF_8));
        clearAuthCookies(exchange);
        String body = "{\"code\":401,\"msg\":\"未授权或Token已过期\"}";
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    private String resolveCookieToken(ServerWebExchange exchange) {
        HttpCookie cookie = exchange.getRequest().getCookies().getFirst(AuthCookieConstants.AUTH_COOKIE_NAME);
        return cookie != null ? cookie.getValue() : null;
    }

    private String resolveRawToken(ServerWebExchange exchange) {
        String token = exchange.getRequest().getHeaders().getFirst(AuthCookieConstants.AUTH_COOKIE_NAME);
        if (!StringUtils.hasText(token)) {
            token = resolveCookieToken(exchange);
        }
        return AuthCookieConstants.unwrapBearerToken(token);
    }

    @Override
    public int getOrder() {
        return -100;
    }

    private boolean hasAuthCookie(ServerWebExchange exchange) {
        return exchange.getRequest().getCookies().getFirst(AuthCookieConstants.AUTH_COOKIE_NAME) != null;
    }

    private boolean mutatesAuthCookie(String path) {
        if (!StringUtils.hasText(path)) {
            return false;
        }
        return "/auth/switchTenant".equals(path)
                || "/auth/refresh-token".equals(path);
    }

    private void refreshAuthCookies(ServerWebExchange exchange, String rawToken) {
        if (!StringUtils.hasText(rawToken)) {
            return;
        }
        boolean secure = isSecureRequest(exchange.getRequest());
        long maxAgeSeconds = sessionVerifier.getExpirationSeconds();
        String csrfToken = resolveCsrfCookie(exchange);
        if (!StringUtils.hasText(csrfToken)) {
            csrfToken = AuthCookieConstants.newCsrfToken();
        }
        addResponseCookie(exchange, AuthCookieConstants.AUTH_COOKIE_NAME, rawToken, true, secure, maxAgeSeconds);
        addResponseCookie(exchange, AuthCookieConstants.CSRF_COOKIE_NAME, csrfToken, false, secure, maxAgeSeconds);
    }

    private void clearAuthCookies(ServerWebExchange exchange) {
        boolean secure = isSecureRequest(exchange.getRequest());
        addResponseCookie(exchange, AuthCookieConstants.AUTH_COOKIE_NAME, "", true, secure, 0);
        addResponseCookie(exchange, AuthCookieConstants.CSRF_COOKIE_NAME, "", false, secure, 0);
    }

    private String resolveCsrfCookie(ServerWebExchange exchange) {
        HttpCookie cookie = exchange.getRequest().getCookies().getFirst(AuthCookieConstants.CSRF_COOKIE_NAME);
        return cookie != null ? cookie.getValue() : null;
    }

    private void addResponseCookie(ServerWebExchange exchange,
                                   String name,
                                   String value,
                                   boolean httpOnly,
                                   boolean secure,
                                   long maxAgeSeconds) {
        ResponseCookie cookie = ResponseCookie.from(name, value)
                .httpOnly(httpOnly)
                .secure(secure)
                .path("/")
                .sameSite(AuthCookieConstants.SAME_SITE)
                .maxAge(Duration.ofSeconds(Math.max(maxAgeSeconds, 0)))
                .build();
        exchange.getResponse().addCookie(cookie);
    }

    private boolean isSecureRequest(ServerHttpRequest request) {
        if (request == null) {
            return false;
        }
        String scheme = request.getURI().getScheme();
        if ("https".equalsIgnoreCase(scheme) || "wss".equalsIgnoreCase(scheme)) {
            return true;
        }
        String forwardedProto = request.getHeaders().getFirst("X-Forwarded-Proto");
        if (StringUtils.hasText(forwardedProto) && "https".equalsIgnoreCase(forwardedProto)) {
            return true;
        }
        String forwardedSsl = request.getHeaders().getFirst("X-Forwarded-Ssl");
        return StringUtils.hasText(forwardedSsl) && "on".equalsIgnoreCase(forwardedSsl);
    }
}
