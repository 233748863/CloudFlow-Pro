package com.cloudflow.auth.webhook.security;

import java.time.LocalDateTime;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 出站 Webhook 精确 8 阶指数退避 + ±15% 随机抖动策略。
 * 投递序列：T0(第1次立即) -> +5s -> +5m -> +30m -> +2h -> +5h -> +10h -> +10h（共 8 次尝试，第 8 次仍失败置为 EXHAUSTED）。
 */
public final class WebhookBackoffPolicy {

    /** 最大总投递尝试次数（T0 + 7 次退避重试 = 8 阶） */
    public static final int MAX_ATTEMPTS = 8;

    /** 抖动比例 ±15% */
    public static final double JITTER_RATIO = 0.15D;

    /** 连续失败触发熔断的最小失败次数阈值 */
    public static final int CIRCUIT_BREAKER_FAIL_THRESHOLD = 50;

    /** 连续失败触发熔断的最短持续小时数 */
    public static final long CIRCUIT_BREAKER_MIN_HOURS = 24L;

    /**
     * 第 k 次（1-indexed）尝试失败后对应的基准退避秒数：
     * 1 -> 5s, 2 -> 300s (5m), 3 -> 1800s (30m), 4 -> 7200s (2h),
     * 5 -> 18000s (5h), 6 -> 36000s (10h), 7 -> 36000s (10h)
     */
    private static final long[] BASE_DELAY_SECONDS = new long[]{
            5L,
            300L,
            1800L,
            7200L,
            18000L,
            36000L,
            36000L
    };

    private WebhookBackoffPolicy() {
    }

    /**
     * 判断第 failedAttemptNo 次失败后是否仍需继续退避重试。
     */
    public static boolean hasNextRetry(int failedAttemptNo) {
        return failedAttemptNo >= 1 && failedAttemptNo < MAX_ATTEMPTS;
    }

    /**
     * 返回指定失败次序对应的无抖动基准延迟秒数（0 表示已耗尽不再重试）。
     */
    public static long baseDelaySeconds(int failedAttemptNo) {
        if (!hasNextRetry(failedAttemptNo)) {
            return 0L;
        }
        return BASE_DELAY_SECONDS[failedAttemptNo - 1];
    }

    /**
     * 计算带 ±15% 随机抖动的下次重试延迟秒数。
     */
    public static long nextDelaySeconds(int failedAttemptNo) {
        double randomFactor = ThreadLocalRandom.current().nextDouble(-1.0D, 1.0D);
        return nextDelaySeconds(failedAttemptNo, randomFactor);
    }

    /**
     * 确定性抖动计算重载（jitterUnit 范围 [-1.0, 1.0]，便于单元测试精确断言边界）。
     */
    public static long nextDelaySeconds(int failedAttemptNo, double jitterUnit) {
        long base = baseDelaySeconds(failedAttemptNo);
        if (base <= 0L) {
            return 0L;
        }
        double clamped = Math.max(-1.0D, Math.min(1.0D, jitterUnit));
        double multiplier = 1.0D + (clamped * JITTER_RATIO);
        return Math.max(1L, Math.round(base * multiplier));
    }

    /**
     * 计算下次计划重试时间；若已达到最大尝试次数则返回 null。
     */
    public static LocalDateTime computeNextRetryTime(LocalDateTime fromTime, int failedAttemptNo) {
        if (!hasNextRetry(failedAttemptNo) || fromTime == null) {
            return null;
        }
        return fromTime.plusSeconds(nextDelaySeconds(failedAttemptNo));
    }

    /**
     * 判断端点是否达到自动熔断条件（连续失败 >= 50 且距首次失败 >= 24 小时）。
     */
    public static boolean shouldTripCircuitBreaker(int consecutiveFailCount, LocalDateTime firstFailTime, LocalDateTime now) {
        if (consecutiveFailCount < CIRCUIT_BREAKER_FAIL_THRESHOLD || firstFailTime == null || now == null) {
            return false;
        }
        return !now.isBefore(firstFailTime.plusHours(CIRCUIT_BREAKER_MIN_HOURS));
    }
}
