package com.cloudflow.gateway.acl;

import com.cloudflow.gateway.filter.AuthFilter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

/**
 * 网关纯响应式用户黑名单过滤器（order = -90）。
 *
 * <p>位于 {@link AuthFilter} (-100) 之后，直接读取验签通过的可信 {@code VERIFIED_USER_ID}，
 * 通过 {@link ReactiveStringRedisTemplate} 异步核查 {@code acl:user:black:{userId}}，
 * 彻底修复旧版在鉴权前读取客户端伪造头导致黑名单完全失效与阻塞 EventLoop 的缺陷。</p>
 *
 * <p>IP 级黑白名单已拆至 {@link IpAclFilter} (-175) 在鉴权前完成。</p>
 */
@Slf4j
@Component
public class BlacklistFilter implements GlobalFilter, Ordered {

    public static final String USER_BLACK_PREFIX = "acl:user:black:";

    @Autowired
    private ReactiveStringRedisTemplate reactiveStringRedisTemplate;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String userId = exchange.getAttribute(AuthFilter.VERIFIED_USER_ID);
        if (!StringUtils.hasText(userId)) {
            return chain.filter(exchange);
        }
        return reactiveStringRedisTemplate.hasKey(USER_BLACK_PREFIX + userId)
                .onErrorResume(err -> {
                    log.warn("异步查询用户黑名单异常 userId={} err={}", userId, err.getMessage());
                    return Mono.just(false);
                })
                .flatMap(banned -> {
                    if (Boolean.TRUE.equals(banned)) {
                        log.warn("用户 {} 命中黑名单, path={}", userId, exchange.getRequest().getURI().getPath());
                        return forbidden(exchange, "USER_BANNED", "用户已被禁止访问");
                    }
                    return chain.filter(exchange);
                });
    }

    private Mono<Void> forbidden(ServerWebExchange exchange, String code, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.FORBIDDEN);
        response.getHeaders().setContentType(new MediaType("application", "json", StandardCharsets.UTF_8));
        response.getHeaders().add("X-Acl-Rule", code == null ? "" : code);
        String body = "{\"code\":403,\"msg\":\"" + message + "\",\"rule\":\"" + (code == null ? "" : code) + "\"}";
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -90;
    }
}
