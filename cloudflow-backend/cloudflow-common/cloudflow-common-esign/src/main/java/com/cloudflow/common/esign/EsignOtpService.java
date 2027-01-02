package com.cloudflow.common.esign;

import org.springframework.data.redis.core.StringRedisTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 电子签意愿核验单次 OTP 验证码服务（Redis 持久化 + 最多 5 次试错锁定 + 单次消费）。
 */
public class EsignOtpService {

    private static final String KEY_PREFIX = "cf:esign:otp:";
    private static final String ATTEMPT_PREFIX = "cf:esign:otp:attempts:";
    private static final int DEFAULT_TTL_SECONDS = 300;
    private static final int MAX_ATTEMPTS = 5;

    private final StringRedisTemplate redisTemplate;
    private final SecureRandom secureRandom = new SecureRandom();
    private final Map<String, LocalOtpEntry> localFallbackStore;

    public EsignOtpService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
        this.localFallbackStore = null;
    }

    /** 仅供无 Redis 的纯单元测试构造使用。 */
    public static EsignOtpService inMemoryForTest() {
        return new EsignOtpService();
    }

    private EsignOtpService() {
        this.redisTemplate = null;
        this.localFallbackStore = new ConcurrentHashMap<>();
    }

    public record OtpIssueResult(
            String bizKey,
            String maskedRecipient,
            String otpCode,
            LocalDateTime expiresAt) {
    }

    private record LocalOtpEntry(String hashedOtp, LocalDateTime expiresAt, int attempts) {
    }

    public OtpIssueResult issueOtp(String bizKey, String recipient, int ttlSeconds) {
        if (bizKey == null || bizKey.isBlank()) {
            throw new IllegalArgumentException("签署业务键不能为空");
        }
        int ttl = ttlSeconds > 0 ? Math.min(ttlSeconds, 1800) : DEFAULT_TTL_SECONDS;
        String otp = String.format("%06d", secureRandom.nextInt(1_000_000));
        String hashed = PdfCoordinateEsignEngine.computeSha256(otp.getBytes(StandardCharsets.UTF_8));
        LocalDateTime expiresAt = LocalDateTime.now().plusSeconds(ttl).withNano(0);

        if (redisTemplate != null) {
            redisTemplate.opsForValue().set(KEY_PREFIX + bizKey, hashed, Duration.ofSeconds(ttl));
            redisTemplate.delete(ATTEMPT_PREFIX + bizKey);
        } else if (localFallbackStore != null) {
            localFallbackStore.put(bizKey, new LocalOtpEntry(hashed, expiresAt, 0));
        } else {
            throw new IllegalStateException("电子签OTP存储未初始化");
        }
        return new OtpIssueResult(bizKey, maskRecipient(recipient), otp, expiresAt);
    }

    public void verifyAndConsumeOtp(String bizKey, String otpCode) {
        if (bizKey == null || bizKey.isBlank()) {
            throw new IllegalArgumentException("签署业务键不能为空");
        }
        if (otpCode == null || !otpCode.trim().matches("\\d{6}")) {
            throw new IllegalArgumentException("请输入有效的6位数字签署验证码");
        }
        String candidateHash = PdfCoordinateEsignEngine.computeSha256(otpCode.trim().getBytes(StandardCharsets.UTF_8));

        if (redisTemplate != null) {
            String key = KEY_PREFIX + bizKey;
            String attemptKey = ATTEMPT_PREFIX + bizKey;
            String storedHash = redisTemplate.opsForValue().get(key);
            if (storedHash == null || storedHash.isBlank()) {
                throw new IllegalArgumentException("签署验证码不存在或已过期，请重新获取");
            }
            Long attempts = redisTemplate.opsForValue().increment(attemptKey);
            if (attempts != null && attempts == 1L) {
                redisTemplate.expire(attemptKey, Duration.ofSeconds(DEFAULT_TTL_SECONDS));
            }
            if (attempts != null && attempts > MAX_ATTEMPTS) {
                redisTemplate.delete(key);
                throw new IllegalArgumentException("验证码错误次数过多已失效，请重新获取");
            }
            boolean matched = MessageDigest.isEqual(
                    storedHash.getBytes(StandardCharsets.UTF_8),
                    candidateHash.getBytes(StandardCharsets.UTF_8));
            if (!matched) {
                throw new IllegalArgumentException("签署验证码不正确，请核对后重试");
            }
            redisTemplate.delete(key);
            redisTemplate.delete(attemptKey);
            return;
        }

        if (localFallbackStore != null) {
            LocalOtpEntry entry = localFallbackStore.get(bizKey);
            if (entry == null || LocalDateTime.now().isAfter(entry.expiresAt())) {
                localFallbackStore.remove(bizKey);
                throw new IllegalArgumentException("签署验证码不存在或已过期，请重新获取");
            }
            int nextAttempts = entry.attempts() + 1;
            if (nextAttempts > MAX_ATTEMPTS) {
                localFallbackStore.remove(bizKey);
                throw new IllegalArgumentException("验证码错误次数过多已失效，请重新获取");
            }
            boolean matched = MessageDigest.isEqual(
                    entry.hashedOtp().getBytes(StandardCharsets.UTF_8),
                    candidateHash.getBytes(StandardCharsets.UTF_8));
            if (!matched) {
                localFallbackStore.put(bizKey, new LocalOtpEntry(entry.hashedOtp(), entry.expiresAt(), nextAttempts));
                throw new IllegalArgumentException("签署验证码不正确，请核对后重试");
            }
            localFallbackStore.remove(bizKey);
            return;
        }
        throw new IllegalStateException("电子签OTP存储未初始化");
    }

    public static String maskRecipient(String recipient) {
        if (recipient == null || recipient.isBlank()) {
            return "***";
        }
        String trimmed = recipient.trim();
        if (trimmed.contains("@")) {
            int at = trimmed.indexOf('@');
            String prefix = at <= 2 ? trimmed.substring(0, 1) : trimmed.substring(0, 2);
            return prefix + "***" + trimmed.substring(at);
        }
        if (trimmed.length() >= 7) {
            return trimmed.substring(0, 3) + "****" + trimmed.substring(trimmed.length() - 4);
        }
        return "***";
    }
}
