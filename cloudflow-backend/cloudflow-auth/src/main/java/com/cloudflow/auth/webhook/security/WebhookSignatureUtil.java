package com.cloudflow.auth.webhook.security;

import com.cloudflow.common.core.exception.ServiceException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Standard Webhooks HMAC-SHA256 签名与双密钥平滑轮换工具。
 * 签名原文格式：{webhook-id}.{webhook-timestamp}.{rawBody}
 * 签名头格式：v1,{Base64(HMAC-SHA256)}（双密钥宽限期内以空格分隔输出两个签名）
 */
public final class WebhookSignatureUtil {

    public static final String SECRET_PREFIX = "whsec_";
    public static final String HEADER_WEBHOOK_ID = "webhook-id";
    public static final String HEADER_WEBHOOK_TIMESTAMP = "webhook-timestamp";
    public static final String HEADER_WEBHOOK_SIGNATURE = "webhook-signature";
    public static final String SIGNATURE_VERSION_PREFIX = "v1,";
    public static final long DEFAULT_TOLERANCE_SECONDS = 300L;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Set<String> RESERVED_HEADERS = Set.of(
            "host",
            "content-length",
            "transfer-encoding",
            "connection",
            "content-type",
            "user-agent"
    );

    private WebhookSignatureUtil() {
    }

    /**
     * 生成 Standard Webhooks 规范密钥（whsec_ + 32 字节随机 Base64）。
     */
    public static String generateSecret() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return SECRET_PREFIX + Base64.getEncoder().encodeToString(bytes);
    }

    /**
     * 生成全局唯一 Standard Webhooks 消息 ID（msg_xxx）。
     */
    public static String generateWebhookUid() {
        return "msg_" + UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * 脱敏回显密钥，仅保留前缀与末 4 位。
     */
    public static String maskSecret(String plainSecret) {
        if (plainSecret == null || plainSecret.isBlank()) {
            return "";
        }
        String trimmed = plainSecret.trim();
        if (trimmed.length() <= 8) {
            return "****";
        }
        String tail = trimmed.substring(trimmed.length() - 4);
        if (trimmed.startsWith(SECRET_PREFIX)) {
            return SECRET_PREFIX + "****" + tail;
        }
        return "****" + tail;
    }

    /**
     * 计算单密钥 Standard Webhooks v1 签名。
     */
    public static String signSingle(String secret, String webhookId, long timestampSeconds, String rawBody) {
        if (secret == null || secret.isBlank()) {
            throw new ServiceException("Webhook 签名密钥不能为空", 500);
        }
        if (webhookId == null || webhookId.isBlank()) {
            throw new ServiceException("webhook-id 不能为空", 400);
        }
        String payload = rawBody == null ? "" : rawBody;
        String signedContent = webhookId + "." + timestampSeconds + "." + payload;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(decodeSecretKeyBytes(secret), "HmacSHA256"));
            byte[] digest = mac.doFinal(signedContent.getBytes(StandardCharsets.UTF_8));
            return SIGNATURE_VERSION_PREFIX + Base64.getEncoder().encodeToString(digest);
        } catch (GeneralSecurityException ex) {
            throw new ServiceException("HMAC-SHA256 签名计算失败", 500, ex);
        }
    }

    /**
     * 构造支持双密钥宽限期平滑轮换的 webhook-signature 请求头值。
     */
    public static String buildSignatureHeader(
            String activeSecret,
            String previousSecret,
            LocalDateTime previousExpireTime,
            LocalDateTime now,
            String webhookId,
            long timestampSeconds,
            String rawBody) {
        String primarySig = signSingle(activeSecret, webhookId, timestampSeconds, rawBody);
        if (previousSecret != null
                && !previousSecret.isBlank()
                && previousExpireTime != null
                && now != null
                && now.isBefore(previousExpireTime)) {
            String previousSig = signSingle(previousSecret, webhookId, timestampSeconds, rawBody);
            return primarySig + " " + previousSig;
        }
        return primarySig;
    }

    /**
     * 校验 webhook-signature 请求头是否与指定密钥及时间容差窗口匹配（常量时间比对，支持空格分隔多签名）。
     */
    public static boolean verifySignature(
            String secret,
            String webhookId,
            long timestampSeconds,
            String rawBody,
            String signatureHeader,
            long nowEpochSeconds,
            long toleranceSeconds) {
        if (secret == null || secret.isBlank()
                || webhookId == null || webhookId.isBlank()
                || signatureHeader == null || signatureHeader.isBlank()) {
            return false;
        }
        if (toleranceSeconds > 0 && Math.abs(nowEpochSeconds - timestampSeconds) > toleranceSeconds) {
            return false;
        }
        String expected = signSingle(secret, webhookId, timestampSeconds, rawBody);
        byte[] expectedBytes = expected.getBytes(StandardCharsets.UTF_8);
        String[] candidates = signatureHeader.trim().split("\\s+");
        for (String candidate : candidates) {
            if (candidate.startsWith(SIGNATURE_VERSION_PREFIX)
                    && MessageDigest.isEqual(expectedBytes, candidate.getBytes(StandardCharsets.UTF_8))) {
                return true;
            }
        }
        return false;
    }

    /**
     * 检查自定义请求头名称是否触碰系统保留头或 webhook-* 命名空间。
     */
    public static boolean isReservedHeaderName(String headerName) {
        if (headerName == null || headerName.isBlank()) {
            return true;
        }
        String lower = headerName.trim().toLowerCase(Locale.ROOT);
        return RESERVED_HEADERS.contains(lower) || lower.startsWith("webhook-");
    }

    private static byte[] decodeSecretKeyBytes(String secret) {
        String trimmed = secret.trim();
        if (trimmed.startsWith(SECRET_PREFIX)) {
            String encoded = trimmed.substring(SECRET_PREFIX.length());
            try {
                return Base64.getDecoder().decode(encoded);
            } catch (IllegalArgumentException ignored) {
                return encoded.getBytes(StandardCharsets.UTF_8);
            }
        }
        return trimmed.getBytes(StandardCharsets.UTF_8);
    }
}
