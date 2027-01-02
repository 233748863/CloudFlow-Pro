package com.cloudflow.auth.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.auth.domain.vo.CacheCommandStatVO;
import com.cloudflow.auth.domain.vo.CacheKeyDetailVO;
import com.cloudflow.auth.domain.vo.CacheKeyGroupVO;
import com.cloudflow.auth.domain.vo.CacheMonitorInfoVO;
import com.cloudflow.auth.platform.PlatformAccessProperties;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.utils.SecurityUtils;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.common.redis.core.RedisCache;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.connection.DataType;
import org.springframework.data.redis.connection.RedisServerCommands;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;

/**
 * 缓存监控控制器（非阻塞 SCAN + 租户前缀隔离 + 敏感键值脱敏）。
 */
@RestController
@RequestMapping("/system/cache")
@RequiredArgsConstructor
public class CacheMonitorController {

    private static final int MAX_SCAN_KEYS = 5000;
    private static final List<String> SENSITIVE_SEGMENTS = List.of(
            "token", "satoken", "secret", "password", "passwd", "pwd",
            "captcha", "totp", "oauth", "auth:session", "private", "cipher", "sms:code"
    );

    private final RedisTemplate<String, Object> redisTemplate;
    private final StringRedisTemplate stringRedisTemplate;
    private final RedisCache redisCache;
    private final ObjectMapper objectMapper;
    private final PlatformAccessProperties platformAccessProperties;

    @GetMapping("/info")
    @SaCheckPermission("system:cache:list")
    public R<CacheMonitorInfoVO> getInfo() {
        Properties info = redisTemplate.execute((RedisCallback<Properties>) RedisServerCommands::info);
        Long dbSize = redisTemplate.execute((RedisCallback<Long>) RedisServerCommands::dbSize);
        Properties commandStats = redisTemplate.execute(
                (RedisCallback<Properties>) connection -> connection.serverCommands().info("commandstats"));

        List<CacheCommandStatVO> commandList = new ArrayList<>();
        if (commandStats != null) {
            for (String key : commandStats.stringPropertyNames()) {
                String property = commandStats.getProperty(key);
                long calls = parseCalls(property);
                commandList.add(new CacheCommandStatVO(key.replace("cmdstat_", ""), calls));
            }
        }
        commandList.sort(Comparator.comparing(CacheCommandStatVO::getCalls).reversed());
        List<CacheCommandStatVO> topCommands = commandList.stream().limit(10).toList();

        String scopePrefix = resolveScopePrefix();
        Set<String> scopedKeys = redisCache.scanRawKeys(scopePrefix + "*", MAX_SCAN_KEYS);
        Map<String, Long> keyGroupMap = new TreeMap<>();
        for (String key : scopedKeys) {
            String visible = stripScopePrefix(key, scopePrefix);
            int idx = visible.indexOf(':');
            String prefix = idx > 0 ? visible.substring(0, idx) : visible;
            keyGroupMap.merge(prefix, 1L, Long::sum);
        }
        List<CacheKeyGroupVO> keyGroups = keyGroupMap.entrySet().stream()
                .map(entry -> new CacheKeyGroupVO(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparing(CacheKeyGroupVO::getCount).reversed())
                .toList();

        CacheMonitorInfoVO vo = new CacheMonitorInfoVO();
        if (info != null) {
            vo.setRedisVersion(info.getProperty("redis_version"));
            vo.setRedisMode(info.getProperty("redis_mode"));
            vo.setUsedMemoryHuman(info.getProperty("used_memory_human"));
            vo.setUsedMemoryPeakHuman(info.getProperty("used_memory_peak_human"));
            vo.setConnectedClients(info.getProperty("connected_clients"));
            vo.setUptimeInSeconds(info.getProperty("uptime_in_seconds"));
            vo.setKeyspaceHits(info.getProperty("keyspace_hits"));
            vo.setKeyspaceMisses(info.getProperty("keyspace_misses"));
        }
        vo.setDbSize(isPlatformAdmin() ? dbSize : (long) scopedKeys.size());
        vo.setTenantScopePrefix(scopePrefix);
        vo.setCommandStats(topCommands);
        vo.setKeyGroups(keyGroups);
        return R.ok(vo);
    }

    @GetMapping("/keys")
    @SaCheckPermission("system:cache:list")
    public R<PageResult<String>> getKeys(
            @RequestParam(defaultValue = "*") String pattern,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize) {
        String scopedPattern = resolveScopedPattern(pattern);
        Set<String> keys = redisCache.scanRawKeys(scopedPattern, MAX_SCAN_KEYS);
        List<String> sortedKeys = keys.stream()
                .filter(k -> !isSensitiveKey(k))
                .sorted()
                .toList();

        int safePageNum = Math.max(pageNum, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), 200);
        long requestedOffset = (long) (safePageNum - 1) * safePageSize;
        int fromIndex = (int) Math.min(requestedOffset, sortedKeys.size());
        int toIndex = Math.min(fromIndex + safePageSize, sortedKeys.size());
        return R.ok(new PageResult<>(sortedKeys.subList(fromIndex, toIndex), sortedKeys.size(), safePageNum, safePageSize));
    }

    @GetMapping("/value")
    @SaCheckPermission("system:cache:list")
    public R<CacheKeyDetailVO> getKeyValue(@RequestParam String key) {
        if (!StringUtils.hasText(key)) {
            return R.fail("Key 不能为空");
        }
        ensureKeyInScope(key);
        Boolean exists = redisTemplate.hasKey(key);
        if (!Boolean.TRUE.equals(exists)) {
            return R.fail("Key 不存在: " + key);
        }

        CacheKeyDetailVO vo = new CacheKeyDetailVO();
        vo.setKey(key);
        DataType type = redisTemplate.type(key);
        vo.setType(type != null ? type.code() : "unknown");
        Long ttl = redisTemplate.getExpire(key, TimeUnit.SECONDS);
        vo.setTtl(ttl != null ? ttl : -2L);

        if (isSensitiveKey(key)) {
            vo.setMasked(true);
            vo.setSize(0L);
            vo.setValue("[敏感缓存键内容已脱敏隐藏]");
            return R.ok(vo);
        }

        vo.setMasked(false);
        try {
            if (type == DataType.STRING) {
                String value = stringRedisTemplate.opsForValue().get(key);
                vo.setSize(value == null ? 0L : (long) value.length());
                vo.setValue(maskSensitiveValue(value));
            } else if (type == DataType.LIST) {
                Long size = stringRedisTemplate.opsForList().size(key);
                long end = Math.min(size != null ? size : 0L, 100L) - 1;
                List<String> list = end >= 0 ? stringRedisTemplate.opsForList().range(key, 0, end) : List.of();
                vo.setSize(size != null ? size : 0L);
                vo.setValue(maskSensitiveValue(toJson(list)));
            } else if (type == DataType.SET) {
                Set<String> members = stringRedisTemplate.opsForSet().members(key);
                vo.setSize(members != null ? (long) members.size() : 0L);
                vo.setValue(maskSensitiveValue(toJson(members)));
            } else if (type == DataType.ZSET) {
                Long size = stringRedisTemplate.opsForZSet().size(key);
                long end = Math.min(size != null ? size : 0L, 100L) - 1;
                Set<String> range = end >= 0 ? stringRedisTemplate.opsForZSet().range(key, 0, end) : Set.of();
                vo.setSize(size != null ? size : 0L);
                vo.setValue(maskSensitiveValue(toJson(range)));
            } else if (type == DataType.HASH) {
                Map<Object, Object> entries = stringRedisTemplate.opsForHash().entries(key);
                vo.setSize((long) entries.size());
                vo.setValue(maskSensitiveValue(toJson(entries)));
            } else {
                vo.setSize(0L);
                vo.setValue("[不支持的类型: " + vo.getType() + "]");
            }
        } catch (Exception e) {
            vo.setSize(0L);
            vo.setValue("[读取失败: " + e.getMessage() + "]");
        }
        return R.ok(vo);
    }

    @SysLog("删除缓存键")
    @DeleteMapping("/key")
    @SaCheckPermission("system:cache:remove")
    public R<Boolean> deleteKey(@RequestParam String key) {
        if (!StringUtils.hasText(key)) {
            return R.fail("Key 不能为空");
        }
        ensureKeyInScope(key);
        if (isSensitiveKey(key)) {
            throw new ServiceException("禁止直接删除认证或安全类缓存键", 403);
        }
        Boolean deleted = redisTemplate.delete(key);
        return R.ok(Boolean.TRUE.equals(deleted));
    }

    @SysLog("按前缀清理缓存")
    @DeleteMapping("/prefix")
    @SaCheckPermission("system:cache:remove")
    public R<Long> deleteByPrefix(@RequestParam String prefix) {
        if (!StringUtils.hasText(prefix) || "*".equals(prefix.trim())) {
            return R.fail("不允许删除全部缓存，请指定具体前缀");
        }
        String scopedPattern = resolveScopedPattern(prefix.endsWith("*") ? prefix : prefix + "*");
        if ("*".equals(scopedPattern) || scopedPattern.equals(resolveScopePrefix() + "*")) {
            return R.fail("请指定更细粒度的业务前缀");
        }
        Set<String> keys = redisCache.scanRawKeys(scopedPattern, MAX_SCAN_KEYS);
        List<String> deletable = keys.stream().filter(k -> !isSensitiveKey(k)).toList();
        if (deletable.isEmpty()) {
            return R.ok(0L);
        }
        Long count = redisTemplate.delete(deletable);
        return R.ok(count != null ? count : 0L);
    }

    private boolean isPlatformAdmin() {
        Long userId = UserContext.getUserId();
        Long tenantId = UserContext.getTenantId();
        return SecurityUtils.isAdmin()
                && userId != null
                && tenantId != null
                && platformAccessProperties.permits(userId, tenantId);
    }

    private String resolveScopePrefix() {
        if (isPlatformAdmin()) {
            return "";
        }
        Long tenantId = UserContext.getTenantId();
        if (tenantId == null) {
            throw new ServiceException("缺少租户上下文，拒绝访问缓存监控", 403);
        }
        return "tenant:" + tenantId + ":";
    }

    private String resolveScopedPattern(String pattern) {
        String clean = StringUtils.hasText(pattern) ? pattern.trim() : "*";
        String scopePrefix = resolveScopePrefix();
        if (scopePrefix.isEmpty()) {
            return clean;
        }
        return clean.startsWith(scopePrefix) ? clean : scopePrefix + clean;
    }

    private void ensureKeyInScope(String key) {
        String scopePrefix = resolveScopePrefix();
        if (!scopePrefix.isEmpty() && !key.startsWith(scopePrefix)) {
            throw new ServiceException("无权访问其他租户的缓存键", 403);
        }
    }

    private String stripScopePrefix(String key, String scopePrefix) {
        if (!scopePrefix.isEmpty() && key.startsWith(scopePrefix)) {
            return key.substring(scopePrefix.length());
        }
        return key;
    }

    private boolean isSensitiveKey(String key) {
        String lower = key == null ? "" : key.toLowerCase(Locale.ROOT);
        for (String seg : SENSITIVE_SEGMENTS) {
            if (lower.contains(seg)) {
                return true;
            }
        }
        return false;
    }

    private String maskSensitiveValue(String value) {
        if (value == null) {
            return null;
        }
        String lower = value.toLowerCase(Locale.ROOT);
        if (lower.contains("password") || lower.contains("secret") || lower.contains("authorization") || lower.contains("bearer ")) {
            return "[包含敏感凭据，已脱敏隐藏]";
        }
        return value.length() > 4096 ? value.substring(0, 4096) + "...(truncated)" : value;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            return String.valueOf(value);
        }
    }

    private long parseCalls(String property) {
        if (!StringUtils.hasText(property)) {
            return 0L;
        }
        for (String part : property.split(",")) {
            if (part.startsWith("calls=")) {
                try {
                    return Long.parseLong(part.substring("calls=".length()));
                } catch (NumberFormatException ignored) {
                    return 0L;
                }
            }
        }
        return 0L;
    }
}
