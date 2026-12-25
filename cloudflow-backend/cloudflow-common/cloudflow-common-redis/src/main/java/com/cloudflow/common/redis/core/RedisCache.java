package com.cloudflow.common.redis.core;

import com.cloudflow.common.redis.support.RuntimeContextBridge;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.stereotype.Component;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Component
public class RedisCache {
    @Autowired
    public RedisTemplate<String, Object> redisTemplate;
    
    // 需要忽略租户隔离的 Key 前缀 (如验证码、登录Token等)
    private static final String[] GLOBAL_PREFIXES = {
        "CAPTCHA:",
        "login_tokens:",          // 登录令牌缓存
        "user_tokens:",           // 用户令牌集合缓存
        "user_menus:",            // 用户菜单树缓存
        "user:datascope:",        // 用户动态数据权限快照（key 内自带 tenantId）
        "sys:config:global:",     // 全局系统配置（不受租户隔离）
        "tenant:"                 // 显式携带租户ID的命名空间（如 tenant:{tenantId}:dict:* / tenant:entitlement:*）
        // 注意：租户级配置使用 "sys:config:tenant:" 前缀，走租户隔离
    };

    /**
     * 获取带租户前缀的 Key
     */
    private String getTenantKey(String key) {
        // 1. 检查是否为全局 Key
        for (String prefix : GLOBAL_PREFIXES) {
            if (key.startsWith(prefix)) {
                return key;
            }
        }
        
        // 2. 检查租户上下文
        Long tenantId = RuntimeContextBridge.getTenantId();
        if (tenantId != null) {
            return tenantId + ":" + key;
        }
        
        // 3. 无租户上下文，默认使用全局 (或报错? 暂回退到 default)
        // 兼容登录前的操作或系统级操作
        return key;
    }

    /**
     * 缓存基本对象
     *
     * @param key   缓存的键值
     * @param value 缓存的值
     */
    public <T> void setCacheObject(final String key, final T value) {
        redisTemplate.opsForValue().set(getTenantKey(key), value);
    }

    /**
     * 缓存基本对象，Integer、String、Entity等
     *
     * @param key      缓存的键值
     * @param value    缓存的值
     * @param timeout  时间
     * @param timeUnit 时间颗粒度
     */
    public <T> void setCacheObject(final String key, final T value, final long timeout, final TimeUnit timeUnit) {
        redisTemplate.opsForValue().set(getTenantKey(key), value, timeout, timeUnit);
    }

    /**
     * 设置有效时间
     *
     * @param key     Redis键
     * @param timeout 超时时间（秒）
     * @return true=设置成功；false=设置失败
     */
    public boolean expire(final String key, final long timeout) {
        return redisTemplate.expire(getTenantKey(key), timeout, TimeUnit.SECONDS);
    }

    /**
     * 设置有效时间
     *
     * @param key     Redis键
     * @param timeout 超时时间
     * @param unit    时间单位
     * @return true=设置成功；false=设置失败
     */
    public boolean expire(final String key, final long timeout, final TimeUnit unit) {
        return redisTemplate.expire(getTenantKey(key), timeout, unit);
    }

    /**
     * 获得缓存的基本对象。
     *
     * @param key 缓存键值
     * @return 缓存键值对应的数据
     */
    @SuppressWarnings("unchecked")
    public <T> T getCacheObject(final String key) {
        ValueOperations<String, Object> operation = redisTemplate.opsForValue();
        return (T) operation.get(getTenantKey(key));
    }

    /**
     * 删除单个对象
     *
     * @param key
     */
    public boolean deleteObject(final String key) {
        return redisTemplate.delete(getTenantKey(key));
    }

    public long deleteObjects(final Collection<String> keys) {
        if (keys.isEmpty()) return 0;
        Long removed = redisTemplate.delete(keys.stream().map(this::getTenantKey).distinct().toList());
        if (removed == null) throw new IllegalStateException("Redis deletion result unavailable");
        return removed;
    }

    /**
     * 缓存Set
     *
     * @param key   缓存键值
     * @param value 缓存的值
     * @return 缓存数据的对象
     */
    public <T> long setCacheSet(final String key, final T value) {
        Long count = redisTemplate.opsForSet().add(getTenantKey(key), value);
        return count == null ? 0 : count;
    }

    /**
     * 获取Set中的所有值
     *
     * @param key 缓存键值
     * @return Set集合
     */
    public Set<Object> getCacheSet(final String key) {
        return redisTemplate.opsForSet().members(getTenantKey(key));
    }

    /**
     * 移除Set中的值
     *
     * @param key   缓存键值
     * @param value 缓存的值
     * @return 移除的数量
     */
    public <T> long removeCacheSet(final String key, final T value) {
        Long count = redisTemplate.opsForSet().remove(getTenantKey(key), value);
        return count == null ? 0 : count;
    }

    /**
     * 递增
     *
     * @param key   缓存键值
     * @return 递增后的值
     */
    public long increment(final String key) {
        Long count = redisTemplate.opsForValue().increment(getTenantKey(key));
        return count == null ? 0 : count;
    }

    /**
     * 递增
     *
     * @param key   缓存键值
     * @param delta 递增因子
     * @return 递增后的值
     */
    public long increment(final String key, long delta) {
        Long count = redisTemplate.opsForValue().increment(getTenantKey(key), delta);
        return count == null ? 0 : count;
    }

    /**
     * ZSet Add
     */
    public boolean setCacheZSet(final String key, final Object value, final double score) {
        return redisTemplate.opsForZSet().add(getTenantKey(key), value, score);
    }

    /**
     * ZSet Range By Score
     */
    public java.util.Set<Object> getCacheZSetRangeByScore(final String key, final double min, final double max) {
        return redisTemplate.opsForZSet().rangeByScore(getTenantKey(key), min, max);
    }

    /**
     * ZSet Remove
     */
    public long removeCacheZSet(final String key, final Object... values) {
        return redisTemplate.opsForZSet().remove(getTenantKey(key), values);
    }

    /**
     * 缓存基本对象（仅当Key不存在时设置）
     *
     * @param key      缓存的键值
     * @param value    缓存的值
     * @param timeout  时间
     * @param timeUnit 时间颗粒度
     * @return true=设置成功（key不存在）；false=设置失败（key已存在）
     */
    public <T> boolean setCacheObjectIfAbsent(final String key, final T value, final long timeout, final TimeUnit timeUnit) {
        Boolean result = redisTemplate.opsForValue().setIfAbsent(getTenantKey(key), value, timeout, timeUnit);
        return result != null && result;
    }

    /**
     * 获取ZSet大小
     */
    public long getCacheZSetSize(final String key) {
        Long size = redisTemplate.opsForZSet().zCard(getTenantKey(key));
        return size == null ? 0 : size;
    }

    /**
     * 按分数范围移除ZSet元素
     */
    public long removeRangeByScore(final String key, final double min, final double max) {
        Long count = redisTemplate.opsForZSet().removeRangeByScore(getTenantKey(key), min, max);
        return count == null ? 0 : count;
    }

    /**
     * 按分数范围获取ZSet元素
     */
    public Set<Object> getCacheZSetByScoreRange(final String key, final double min, final double max) {
        return redisTemplate.opsForZSet().rangeByScore(getTenantKey(key), min, max);
    }

    /**
     * 按分数范围移除ZSet元素（别名）
     */
    public long removeCacheZSetByScoreRange(final String key, final double min, final double max) {
        return removeRangeByScore(key, min, max);
    }

    /**
     * 非阻塞 SCAN 扫描匹配模式的所有 Key（替代阻塞式 KEYS）。
     */
    public Collection<String> keys(final String pattern) {
        return scanKeys(getTenantKey(pattern), 5000);
    }

    /**
     * 非阻塞 SCAN 扫描原始模式（不自动追加租户前缀）。
     */
    public Set<String> scanRawKeys(final String rawPattern, final int maxCount) {
        return scanKeys(rawPattern, maxCount);
    }

    private Set<String> scanKeys(final String resolvedPattern, final int maxCount) {
        int limit = maxCount > 0 ? maxCount : 5000;
        Set<String> matched = new LinkedHashSet<>();
        redisTemplate.execute((RedisCallback<Void>) connection -> {
            ScanOptions options = ScanOptions.scanOptions().match(resolvedPattern).count(200).build();
            try (Cursor<byte[]> cursor = connection.keyCommands().scan(options)) {
                while (cursor.hasNext() && matched.size() < limit) {
                    matched.add(new String(cursor.next(), StandardCharsets.UTF_8));
                }
            }
            return null;
        });
        return matched;
    }

    /**
     * 检查Key是否存在
     */
    public boolean hasKey(final String key) {
        Boolean result = redisTemplate.hasKey(getTenantKey(key));
        return result != null && result;
    }

    /**
     * 获取Key的过期时间
     */
    public long getExpire(final String key) {
        Long expire = redisTemplate.getExpire(getTenantKey(key));
        return expire == null ? -1 : expire;
    }
}
