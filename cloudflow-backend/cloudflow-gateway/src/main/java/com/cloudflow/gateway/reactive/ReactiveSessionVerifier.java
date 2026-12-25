package com.cloudflow.gateway.reactive;

import com.cloudflow.common.core.security.LoginSessionPrincipal;
import com.cloudflow.common.redis.config.SysConfigKeys;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 网关纯响应式会话校验器。
 *
 * <p>直接通过 {@link ReactiveStringRedisTemplate} 读取 Sa-Token 在 Redis 中写入的
 * Token 映射与强类型 {@link LoginSessionPrincipal} 会话数据，支持非阻塞滑动续期。</p>
 */
@Slf4j
@Component
public class ReactiveSessionVerifier {

    private static final long SECONDS_PER_MINUTE = 60L;
    private static final int DEFAULT_TOKEN_EXPIRATION_MINUTES = 30;
    private static final int DEFAULT_TOKEN_REFRESH_TIME_MINUTES = 20;

    private final ReactiveStringRedisTemplate reactiveStringRedisTemplate;
    private final ReactiveSysConfigService sysConfigService;
    private final ObjectMapper objectMapper;
    private final String tokenName;

    public ReactiveSessionVerifier(
            ReactiveStringRedisTemplate reactiveStringRedisTemplate,
            ReactiveSysConfigService sysConfigService,
            ObjectMapper objectMapper,
            @Value("${sa-token.token-name:Authorization}") String tokenName) {
        this.reactiveStringRedisTemplate = reactiveStringRedisTemplate;
        this.sysConfigService = sysConfigService;
        this.objectMapper = objectMapper;
        this.tokenName = StringUtils.hasText(tokenName) ? tokenName : "Authorization";
    }

    public long getExpirationSeconds() {
        int minutes = sysConfigService.getInt(SysConfigKeys.SECURITY_TOKEN_EXPIRATION, DEFAULT_TOKEN_EXPIRATION_MINUTES);
        return Math.max(1, minutes) * SECONDS_PER_MINUTE;
    }

    private long getRefreshThresholdSeconds() {
        int minutes = sysConfigService.getInt(SysConfigKeys.SECURITY_TOKEN_REFRESH_TIME, DEFAULT_TOKEN_REFRESH_TIME_MINUTES);
        return Math.max(1, minutes) * SECONDS_PER_MINUTE;
    }

    public Mono<LoginSessionPrincipal> verifyToken(String rawToken) {
        if (!StringUtils.hasText(rawToken)) {
            return Mono.empty();
        }
        String tokenKey = tokenName + ":login:token:" + rawToken;
        return reactiveStringRedisTemplate.opsForValue().get(tokenKey)
                .map(ReactiveSessionVerifier::unwrapQuotes)
                .filter(StringUtils::hasText)
                .flatMap(loginId -> reactiveStringRedisTemplate.getExpire(tokenKey)
                        .flatMap(ttl -> {
                            long remainingSeconds = ttl.getSeconds();
                            if (remainingSeconds == -2L) {
                                return Mono.empty();
                            }
                            String sessionKey = tokenName + ":login:session:" + loginId;
                            return reactiveStringRedisTemplate.opsForValue().get(sessionKey)
                                    .flatMap(sessionJson -> {
                                        LoginSessionPrincipal principal = parsePrincipal(sessionJson, rawToken, remainingSeconds);
                                        if (principal == null) {
                                            return Mono.empty();
                                        }
                                        long refreshThreshold = getRefreshThresholdSeconds();
                                        if (remainingSeconds > 0 && remainingSeconds <= refreshThreshold) {
                                            long fullSeconds = getExpirationSeconds();
                                            return reactiveStringRedisTemplate.expire(tokenKey, Duration.ofSeconds(fullSeconds))
                                                    .onErrorResume(err -> Mono.just(false))
                                                    .thenReturn(principal);
                                        }
                                        return Mono.just(principal);
                                    });
                        }))
                .onErrorResume(err -> {
                    log.warn("响应式校验 Token 异常: {}", err.getMessage());
                    return Mono.empty();
                });
    }

    LoginSessionPrincipal parsePrincipal(String sessionJson, String rawToken, long remainingSeconds) {
        if (!StringUtils.hasText(sessionJson)) {
            return null;
        }
        try {
            JsonNode root = objectMapper.readTree(sessionJson);
            JsonNode dataMap = root.path("dataMap");
            if (dataMap.isMissingNode() || dataMap.isNull()) {
                return null;
            }
            JsonNode node = dataMap.path(LoginSessionPrincipal.SESSION_KEY);
            if (node.isMissingNode() || node.isNull()) {
                return null;
            }
            if (node.isArray() && node.size() == 2 && node.get(1).isObject()) {
                node = node.get(1);
            }
            Long userId = readLong(node, "userId");
            if (userId == null) {
                return null;
            }
            return LoginSessionPrincipal.builder()
                    .userId(userId)
                    .tenantId(readLong(node, "tenantId"))
                    .ownerTenantId(readLong(node, "ownerTenantId"))
                    .tenantCode(readText(node, "tenantCode"))
                    .tenantName(readText(node, "tenantName"))
                    .deptId(readLong(node, "deptId"))
                    .deptName(readText(node, "deptName"))
                    .username(readText(node, "username"))
                    .nickName(readText(node, "nickName"))
                    .avatar(readText(node, "avatar"))
                    .userVersion(readLong(node, "userVersion"))
                    .forcePasswordChange(readBoolean(node, "forcePasswordChange"))
                    .roleKeys(readStringSet(node, "roleKeys"))
                    .permissions(readStringSet(node, "permissions"))
                    .dataScope(readInt(node, "dataScope"))
                    .dsDeptIds(readLongList(node, "dsDeptIds"))
                    .token(rawToken)
                    .loginTime(readLong(node, "loginTime"))
                    .expireTime(remainingSeconds >= 0 ? System.currentTimeMillis() + remainingSeconds * 1000L : null)
                    .build();
        } catch (Exception ex) {
            log.warn("解析 Redis 会话主体失败: {}", ex.getMessage());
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

    private static String readText(JsonNode node, String field) {
        JsonNode child = node.path(field);
        if (child.isMissingNode() || child.isNull()) {
            return null;
        }
        return child.asText();
    }

    private static Boolean readBoolean(JsonNode node, String field) {
        JsonNode child = node.path(field);
        if (child.isMissingNode() || child.isNull()) {
            return null;
        }
        return child.asBoolean();
    }

    private static Long readLong(JsonNode node, String field) {
        JsonNode child = node.path(field);
        if (child.isMissingNode() || child.isNull()) {
            return null;
        }
        if (child.isNumber()) {
            return child.longValue();
        }
        String text = child.asText();
        if (!StringUtils.hasText(text)) {
            return null;
        }
        try {
            return Long.valueOf(text.trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static Integer readInt(JsonNode node, String field) {
        Long value = readLong(node, field);
        return value == null ? null : value.intValue();
    }

    private static Set<String> readStringSet(JsonNode node, String field) {
        Set<String> result = new LinkedHashSet<>();
        JsonNode child = unwrapTypedCollection(node.path(field));
        if (child != null && child.isArray()) {
            for (JsonNode item : child) {
                if (item != null && !item.isNull()) {
                    result.add(item.asText());
                }
            }
        }
        return result;
    }

    private static List<Long> readLongList(JsonNode node, String field) {
        List<Long> result = new ArrayList<>();
        JsonNode child = unwrapTypedCollection(node.path(field));
        if (child != null && child.isArray()) {
            for (JsonNode item : child) {
                if (item != null && !item.isNull()) {
                    try {
                        result.add(item.isNumber() ? item.longValue() : Long.valueOf(item.asText().trim()));
                    } catch (NumberFormatException ignored) {
                        // ignore invalid item
                    }
                }
            }
        }
        return result;
    }

    private static JsonNode unwrapTypedCollection(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        if (node.isArray() && node.size() == 2 && node.get(0).isTextual() && node.get(1).isArray()) {
            return node.get(1);
        }
        return node;
    }
}
