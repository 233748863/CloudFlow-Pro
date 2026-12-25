package com.cloudflow.gateway.reactive;

import com.cloudflow.common.security.oauth2.OAuthFailure;
import com.cloudflow.common.security.oauth2.OAuthIdentity;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Mono;

import java.time.Duration;

/**
 * 网关纯响应式 OAuth2 令牌投影器（零阻塞 Redis IO）。
 */
@Component
@RequiredArgsConstructor
public class ReactiveOAuthTokenProjector {

    private static final String KEY_PREFIX = "oauth2-session:oauth2:token:oauth2_projection_";

    private final ReactiveStringRedisTemplate reactiveStringRedisTemplate;

    public Mono<OAuthIdentity> project(OAuthIdentity identity) {
        long seconds = (identity.expiresAt() - System.currentTimeMillis()) / 1000L;
        if (seconds <= 0L) {
            return Mono.error(OAuthFailure.unauthenticated());
        }
        String hash = identity.tokenHash();
        if (hash == null || !hash.matches("[0-9a-f]{64}")) {
            return Mono.error(OAuthFailure.unauthenticated());
        }
        String key = KEY_PREFIX + hash;
        String expectedAccessId = identity.accessId().toString();
        return reactiveStringRedisTemplate.opsForValue().get(key)
                .defaultIfEmpty("")
                .flatMap(existing -> {
                    String normalized = unwrapQuotes(existing);
                    if (StringUtils.hasText(normalized) && !expectedAccessId.equals(normalized)) {
                        return Mono.error(OAuthFailure.unauthenticated());
                    }
                    if (!StringUtils.hasText(normalized)) {
                        return reactiveStringRedisTemplate.opsForValue()
                                .set(key, expectedAccessId, Duration.ofSeconds(seconds))
                                .thenReturn(identity);
                    }
                    return reactiveStringRedisTemplate.getExpire(key)
                            .flatMap(ttl -> ttl.getSeconds() > 0L
                                    ? Mono.just(identity)
                                    : reactiveStringRedisTemplate.opsForValue()
                                            .set(key, expectedAccessId, Duration.ofSeconds(seconds))
                                            .thenReturn(identity));
                });
    }

    private static String unwrapQuotes(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.length() >= 2 && trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
            return trimmed.substring(1, trimmed.length() - 1);
        }
        return trimmed;
    }
}
