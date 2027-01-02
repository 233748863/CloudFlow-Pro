package com.cloudflow.common.redis.feature;

import com.cloudflow.common.core.feature.FeatureFlagEvaluator;
import com.cloudflow.common.core.feature.FeatureFlagSnapshot;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 跨微服务共享的灰度开关读取器（本地短期 volatile 缓存 + Redis Pub/Sub 秒级失效广播）。
 */
@Slf4j
public class RedisFeatureFlagReader {

    public static final String SNAPSHOT_KEY = "cf:feature-flags:snapshot";
    public static final String INVALIDATE_CHANNEL = "cloudflow:feature-flag:invalidate";
    private static final long CACHE_TTL_MS = 15_000L;

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    private volatile FeatureFlagSnapshot cachedSnapshot;
    private volatile long cachedAtEpochMs;

    public RedisFeatureFlagReader(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper == null ? new ObjectMapper() : objectMapper;
    }

    public void invalidateLocalCache() {
        this.cachedAtEpochMs = 0L;
        this.cachedSnapshot = null;
    }

    public void publishSnapshot(FeatureFlagSnapshot snapshot) {
        if (snapshot == null || redisTemplate == null) {
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(snapshot);
            redisTemplate.opsForValue().set(SNAPSHOT_KEY, json);
            this.cachedSnapshot = snapshot;
            this.cachedAtEpochMs = System.currentTimeMillis();
            redisTemplate.convertAndSend(INVALIDATE_CHANNEL, String.valueOf(snapshot.versionEpochMillis()));
        } catch (Exception e) {
            log.warn("发布灰度开关快照至 Redis 失败: {}", e.getMessage());
        }
    }

    public boolean isEnabled(String flagKey, Long tenantId) {
        if (flagKey == null || flagKey.isBlank()) {
            return true;
        }
        FeatureFlagSnapshot snapshot = loadSnapshot();
        return FeatureFlagEvaluator.evaluateFromSnapshot(snapshot, flagKey, tenantId);
    }

    public List<String> listEnabledFlags(Long tenantId) {
        FeatureFlagSnapshot snapshot = loadSnapshot();
        if (snapshot == null || snapshot.flags() == null || snapshot.flags().isEmpty()) {
            return Collections.emptyList();
        }
        List<String> enabled = new ArrayList<>();
        for (Map.Entry<String, FeatureFlagSnapshot.FlagRule> entry : snapshot.flags().entrySet()) {
            if (FeatureFlagEvaluator.evaluateFromSnapshot(snapshot, entry.getKey(), tenantId)) {
                enabled.add(entry.getKey());
            }
        }
        Collections.sort(enabled);
        return enabled;
    }

    public FeatureFlagSnapshot loadSnapshot() {
        long now = System.currentTimeMillis();
        FeatureFlagSnapshot local = this.cachedSnapshot;
        if (local != null && (now - this.cachedAtEpochMs) < CACHE_TTL_MS) {
            return local;
        }
        if (redisTemplate == null) {
            return local;
        }
        try {
            String raw = redisTemplate.opsForValue().get(SNAPSHOT_KEY);
            if (raw == null || raw.isBlank()) {
                return null;
            }
            FeatureFlagSnapshot parsed = objectMapper.readValue(raw, FeatureFlagSnapshot.class);
            this.cachedSnapshot = parsed;
            this.cachedAtEpochMs = now;
            return parsed;
        } catch (Exception e) {
            log.warn("读取 Redis 灰度开关快照失败，降级使用本地缓存: {}", e.getMessage());
            return local;
        }
    }
}
