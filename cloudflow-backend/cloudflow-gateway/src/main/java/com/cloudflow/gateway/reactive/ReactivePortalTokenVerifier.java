package com.cloudflow.gateway.reactive;

import com.cloudflow.common.security.portal.PortalIdentity;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Mono;

/**
 * 网关纯响应式客户门户 Token 校验器（零阻塞 Redis IO）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReactivePortalTokenVerifier {

    public static final String HEADER = "portal-token";
    private static final String LOGIN_TYPE = "portal";
    private static final String SESSION_KEY = "cloudflow:portalIdentity";
    private static final long IDLE_MILLIS = 1_800_000L;

    private final ReactiveStringRedisTemplate reactiveStringRedisTemplate;
    private final ObjectMapper objectMapper;

    public Mono<PortalIdentity> verify(String token) {
        if (token == null || !token.matches("p_[A-Za-z0-9_-]{43}")) {
            return Mono.empty();
        }
        String tokenKey = HEADER + ":" + LOGIN_TYPE + ":token:" + token;
        String activeKey = HEADER + ":" + LOGIN_TYPE + ":last-active:" + token;
        String sessionKey = HEADER + ":" + LOGIN_TYPE + ":token-session:" + token;

        return reactiveStringRedisTemplate.opsForValue().get(tokenKey)
                .map(ReactivePortalTokenVerifier::unwrapQuotes)
                .filter(StringUtils::hasText)
                .flatMap(loginId -> reactiveStringRedisTemplate.getExpire(tokenKey)
                        .filter(ttl -> ttl.getSeconds() > 0 || ttl.getSeconds() == -1L)
                        .flatMap(ttl -> checkActiveNotExpired(activeKey))
                        .flatMap(ok -> reactiveStringRedisTemplate.opsForValue().get(sessionKey))
                        .flatMap(json -> {
                            PortalIdentity identity = parseIdentity(json);
                            if (identity == null || !identity.portalUserId().toString().equals(loginId)) {
                                return Mono.empty();
                            }
                            return Mono.just(identity);
                        }));
    }

    private Mono<Boolean> checkActiveNotExpired(String activeKey) {
        return reactiveStringRedisTemplate.opsForValue().get(activeKey)
                .map(ReactivePortalTokenVerifier::unwrapQuotes)
                .flatMap(value -> {
                    try {
                        long lastActive = Long.parseLong(value);
                        if (System.currentTimeMillis() - lastActive > IDLE_MILLIS) {
                            return Mono.<Boolean>empty();
                        }
                        return Mono.just(true);
                    } catch (NumberFormatException ignored) {
                        return Mono.<Boolean>empty();
                    }
                })
                .switchIfEmpty(Mono.just(true));
    }

    private PortalIdentity parseIdentity(String sessionJson) {
        if (!StringUtils.hasText(sessionJson)) {
            return null;
        }
        try {
            JsonNode root = objectMapper.readTree(sessionJson);
            JsonNode node = root.path("dataMap").path(SESSION_KEY);
            if (node.isMissingNode() || node.isNull()) {
                return null;
            }
            if (node.isArray() && node.size() == 2 && node.get(1).isObject()) {
                node = node.get(1);
            }
            Long portalUserId = readLong(node, "portalUserId");
            Long tenantId = readLong(node, "tenantId");
            Long customerId = readLong(node, "customerId");
            Long contactId = readLong(node, "contactId");
            Long sessionVersion = readLong(node, "sessionVersion");
            Long contactVersion = readLong(node, "contactVersion");
            if (portalUserId == null || tenantId == null || customerId == null || contactId == null
                    || sessionVersion == null || contactVersion == null) {
                return null;
            }
            return new PortalIdentity(portalUserId, tenantId, customerId, contactId,
                    Math.toIntExact(sessionVersion), Math.toIntExact(contactVersion));
        } catch (Exception ex) {
            log.warn("解析门户会话主体失败: {}", ex.getMessage());
            return null;
        }
    }

    private static String unwrapQuotes(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() >= 2 && trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
            return trimmed.substring(1, trimmed.length() - 1);
        }
        return trimmed;
    }

    private static Long readLong(JsonNode node, String field) {
        JsonNode child = node.path(field);
        if (child.isMissingNode() || child.isNull()) {
            return null;
        }
        if (child.isNumber()) {
            return child.longValue();
        }
        try {
            return Long.valueOf(child.asText().trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
