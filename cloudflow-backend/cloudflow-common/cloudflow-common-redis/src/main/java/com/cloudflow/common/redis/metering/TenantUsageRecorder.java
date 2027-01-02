package com.cloudflow.common.redis.metering;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 跨微服务无锁实时租户资源用量计数器（Redis Hash 按租户+自然日聚合，35 天自动过期）。
 */
@Slf4j
public class TenantUsageRecorder {

    public static final String METRIC_ACTIVE_USERS = "ACTIVE_USERS";
    public static final String METRIC_STORAGE_MB = "STORAGE_MB";
    public static final String METRIC_OPEN_API_CALLS = "OPEN_API_CALLS";
    public static final String METRIC_AUTOMATION_RUNS = "AUTOMATION_RUNS";
    public static final String METRIC_WEBHOOK_DELIVERIES = "WEBHOOK_DELIVERIES";
    public static final String METRIC_ESIGN_ENVELOPES = "ESIGN_ENVELOPES";

    private static final String KEY_PREFIX = "cf:usage:daily:";
    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final Duration KEY_TTL = Duration.ofDays(35);

    private final StringRedisTemplate redisTemplate;

    public TenantUsageRecorder(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public void increment(Long tenantId, String metricCode, long delta) {
        if (redisTemplate == null || tenantId == null || tenantId <= 0 || metricCode == null || delta <= 0) {
            return;
        }
        try {
            String key = dailyKey(tenantId, LocalDate.now());
            redisTemplate.opsForHash().increment(key, metricCode, delta);
            redisTemplate.expire(key, KEY_TTL);
        } catch (Exception e) {
            log.debug("记录租户实时用量失败(降级忽略): tenantId={}, metric={}, err={}", tenantId, metricCode, e.getMessage());
        }
    }

    public long readDaily(Long tenantId, LocalDate date, String metricCode) {
        if (redisTemplate == null || tenantId == null || date == null || metricCode == null) {
            return 0L;
        }
        try {
            Object raw = redisTemplate.opsForHash().get(dailyKey(tenantId, date), metricCode);
            if (raw == null) {
                return 0L;
            }
            return Long.parseLong(String.valueOf(raw));
        } catch (Exception e) {
            return 0L;
        }
    }

    public Map<String, Long> readDailyAll(Long tenantId, LocalDate date) {
        if (redisTemplate == null || tenantId == null || date == null) {
            return Collections.emptyMap();
        }
        try {
            Map<Object, Object> raw = redisTemplate.opsForHash().entries(dailyKey(tenantId, date));
            if (raw == null || raw.isEmpty()) {
                return Collections.emptyMap();
            }
            Map<String, Long> result = new LinkedHashMap<>();
            for (Map.Entry<Object, Object> entry : raw.entrySet()) {
                try {
                    result.put(String.valueOf(entry.getKey()), Long.parseLong(String.valueOf(entry.getValue())));
                } catch (NumberFormatException ignored) {
                    // skip non-numeric entries
                }
            }
            return result;
        } catch (Exception e) {
            return Collections.emptyMap();
        }
    }

    public static String dailyKey(Long tenantId, LocalDate date) {
        return KEY_PREFIX + tenantId + ":" + DAY_FMT.format(date);
    }
}
