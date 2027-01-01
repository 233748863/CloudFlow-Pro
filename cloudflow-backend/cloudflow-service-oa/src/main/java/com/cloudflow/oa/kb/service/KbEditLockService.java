package com.cloudflow.oa.kb.service;

import com.cloudflow.oa.kb.vo.KbEditLockVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

/**
 * 知识文档编辑软锁服务（Redis 120s 租约 + 续期，Redis 异常时优雅降级不阻断主流程）。
 */
@Slf4j
@Service
public class KbEditLockService {

    public static final long LOCK_TTL_SECONDS = 120L;
    private static final String KEY_PREFIX = "oa:kb:edit-lock:";

    private final StringRedisTemplate stringRedisTemplate;

    public KbEditLockService(ObjectProvider<StringRedisTemplate> redisTemplateProvider) {
        this.stringRedisTemplate = redisTemplateProvider != null ? redisTemplateProvider.getIfAvailable() : null;
    }

    public KbEditLockVO acquireOrRenew(Long tenantId, Long pageId, Long userId, String userName) {
        if (stringRedisTemplate == null) {
            return degradedLock(pageId, userId, userName);
        }
        String key = buildKey(tenantId, pageId);
        try {
            String existingRaw = stringRedisTemplate.opsForValue().get(key);
            if (StringUtils.hasText(existingRaw)) {
                KbEditLockVO existing = parseLockValue(pageId, existingRaw, userId, getRemainingTtl(key));
                if (existing != null && !Boolean.TRUE.equals(existing.getOwnedByCurrentUser())) {
                    return existing;
                }
            }
            long expireAtMs = System.currentTimeMillis() + LOCK_TTL_SECONDS * 1000L;
            String safeName = userName != null ? userName.replace("|", " ") : String.valueOf(userId);
            String payload = userId + "|" + expireAtMs + "|" + safeName;
            stringRedisTemplate.opsForValue().set(key, payload, Duration.ofSeconds(LOCK_TTL_SECONDS));

            KbEditLockVO acquired = new KbEditLockVO();
            acquired.setPageId(pageId);
            acquired.setLocked(Boolean.TRUE);
            acquired.setOwnedByCurrentUser(Boolean.TRUE);
            acquired.setEditorUserId(userId);
            acquired.setEditorUserName(safeName);
            acquired.setExpireAt(toLocalDateTime(expireAtMs));
            acquired.setTtlSeconds(LOCK_TTL_SECONDS);
            acquired.setDegraded(Boolean.FALSE);
            return acquired;
        } catch (RuntimeException ex) {
            log.warn("知识页面编辑软锁 Redis 不可用，已优雅降级放行: tenantId={}, pageId={}, err={}",
                    tenantId, pageId, ex.getMessage());
            return degradedLock(pageId, userId, userName);
        }
    }

    public KbEditLockVO getLockStatus(Long tenantId, Long pageId, Long currentUserId) {
        if (stringRedisTemplate == null) {
            return unlocked(pageId, true);
        }
        String key = buildKey(tenantId, pageId);
        try {
            String raw = stringRedisTemplate.opsForValue().get(key);
            if (!StringUtils.hasText(raw)) {
                return unlocked(pageId, false);
            }
            KbEditLockVO parsed = parseLockValue(pageId, raw, currentUserId, getRemainingTtl(key));
            return parsed != null ? parsed : unlocked(pageId, false);
        } catch (RuntimeException ex) {
            log.warn("读取知识页面编辑软锁状态失败，已优雅降级: tenantId={}, pageId={}, err={}",
                    tenantId, pageId, ex.getMessage());
            return unlocked(pageId, true);
        }
    }

    public void release(Long tenantId, Long pageId, Long userId) {
        if (stringRedisTemplate == null || userId == null) {
            return;
        }
        String key = buildKey(tenantId, pageId);
        try {
            String raw = stringRedisTemplate.opsForValue().get(key);
            if (!StringUtils.hasText(raw)) {
                return;
            }
            KbEditLockVO parsed = parseLockValue(pageId, raw, userId, 0L);
            if (parsed != null && Objects.equals(parsed.getEditorUserId(), userId)) {
                stringRedisTemplate.delete(key);
            }
        } catch (RuntimeException ex) {
            log.warn("释放知识页面编辑软锁失败，忽略降级: tenantId={}, pageId={}, err={}",
                    tenantId, pageId, ex.getMessage());
        }
    }

    private long getRemainingTtl(String key) {
        Long ttl = stringRedisTemplate.getExpire(key, TimeUnit.SECONDS);
        return ttl != null && ttl > 0L ? ttl : LOCK_TTL_SECONDS;
    }

    private KbEditLockVO parseLockValue(Long pageId, String raw, Long currentUserId, long ttlSeconds) {
        String[] parts = raw.split("\\|", 3);
        if (parts.length < 3) {
            return null;
        }
        try {
            Long ownerId = Long.valueOf(parts[0]);
            long expireAtMs = Long.parseLong(parts[1]);
            String ownerName = parts[2];
            KbEditLockVO vo = new KbEditLockVO();
            vo.setPageId(pageId);
            vo.setLocked(Boolean.TRUE);
            vo.setOwnedByCurrentUser(Objects.equals(ownerId, currentUserId));
            vo.setEditorUserId(ownerId);
            vo.setEditorUserName(ownerName);
            vo.setExpireAt(toLocalDateTime(expireAtMs));
            vo.setTtlSeconds(ttlSeconds);
            vo.setDegraded(Boolean.FALSE);
            return vo;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private KbEditLockVO unlocked(Long pageId, boolean degraded) {
        KbEditLockVO vo = new KbEditLockVO();
        vo.setPageId(pageId);
        vo.setLocked(Boolean.FALSE);
        vo.setOwnedByCurrentUser(Boolean.FALSE);
        vo.setTtlSeconds(0L);
        vo.setDegraded(degraded);
        return vo;
    }

    private KbEditLockVO degradedLock(Long pageId, Long userId, String userName) {
        KbEditLockVO vo = new KbEditLockVO();
        vo.setPageId(pageId);
        vo.setLocked(Boolean.FALSE);
        vo.setOwnedByCurrentUser(Boolean.TRUE);
        vo.setEditorUserId(userId);
        vo.setEditorUserName(userName);
        vo.setTtlSeconds(0L);
        vo.setDegraded(Boolean.TRUE);
        return vo;
    }

    private LocalDateTime toLocalDateTime(long epochMillis) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneId.systemDefault());
    }

    private String buildKey(Long tenantId, Long pageId) {
        return KEY_PREFIX + tenantId + ":" + pageId;
    }
}
