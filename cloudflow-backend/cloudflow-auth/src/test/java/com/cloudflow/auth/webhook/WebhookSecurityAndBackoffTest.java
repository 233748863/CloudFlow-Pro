package com.cloudflow.auth.webhook;

import com.cloudflow.auth.webhook.security.SafeOutboundUrlValidator;
import com.cloudflow.auth.webhook.security.ValidatedOutboundUrl;
import com.cloudflow.auth.webhook.security.WebhookBackoffPolicy;
import com.cloudflow.auth.webhook.security.WebhookSignatureUtil;
import com.cloudflow.common.core.exception.ServiceException;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.time.Instant;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebhookSecurityAndBackoffTest {

    @Test
    void standardWebhooksHmacDualSecretRotationAndVerificationWork() {
        String oldSecret = WebhookSignatureUtil.generateSecret();
        String newSecret = WebhookSignatureUtil.generateSecret();
        assertTrue(oldSecret.startsWith("whsec_"));
        assertTrue(WebhookSignatureUtil.maskSecret(newSecret).startsWith("whsec_****"));

        String webhookId = WebhookSignatureUtil.generateWebhookUid();
        long ts = Instant.now().getEpochSecond();
        String rawBody = "{\"eventType\":\"oa.contract.signed\",\"contractNo\":\"HT-2026-0088\"}";
        LocalDateTime now = LocalDateTime.of(2026, 12, 31, 10, 0, 0);

        // 1. 双密钥宽限期内同时输出两个签名，新旧密钥均可通过验签
        LocalDateTime graceExpire = now.plusHours(24);
        String dualHeader = WebhookSignatureUtil.buildSignatureHeader(
                newSecret, oldSecret, graceExpire, now, webhookId, ts, rawBody);
        String[] signatures = dualHeader.split("\\s+");
        assertEquals(2, signatures.length);
        assertTrue(signatures[0].startsWith("v1,"));
        assertTrue(signatures[1].startsWith("v1,"));

        assertTrue(WebhookSignatureUtil.verifySignature(newSecret, webhookId, ts, rawBody, dualHeader, ts + 10, 300));
        assertTrue(WebhookSignatureUtil.verifySignature(oldSecret, webhookId, ts, rawBody, dualHeader, ts + 10, 300));

        // 2. 载荷篡改或超出时间容差窗口均拒绝
        assertFalse(WebhookSignatureUtil.verifySignature(newSecret, webhookId, ts, rawBody + " ", dualHeader, ts + 10, 300));
        assertFalse(WebhookSignatureUtil.verifySignature(newSecret, webhookId, ts, rawBody, dualHeader, ts + 600, 300));

        // 3. 宽限期满后仅输出新签名，旧密钥失效
        LocalDateTime afterGrace = graceExpire.plusMinutes(1);
        String singleHeader = WebhookSignatureUtil.buildSignatureHeader(
                newSecret, oldSecret, graceExpire, afterGrace, webhookId, ts, rawBody);
        assertEquals(1, singleHeader.split("\\s+").length);
        assertTrue(WebhookSignatureUtil.verifySignature(newSecret, webhookId, ts, rawBody, singleHeader, ts, 300));
        assertFalse(WebhookSignatureUtil.verifySignature(oldSecret, webhookId, ts, rawBody, singleHeader, ts, 300));
    }

    @Test
    void ssrfValidatorBlocksLoopbackPrivateCloudMetadataAndNonHttps() {
        SafeOutboundUrlValidator prodValidator = new SafeOutboundUrlValidator(
                false,
                false,
                host -> switch (host) {
                    case "127.0.0.1" -> new InetAddress[]{InetAddress.getByAddress(new byte[]{127, 0, 0, 1})};
                    case "10.0.0.8" -> new InetAddress[]{InetAddress.getByAddress(new byte[]{10, 0, 0, 8})};
                    case "172.16.5.9" -> new InetAddress[]{InetAddress.getByAddress(new byte[]{(byte) 172, 16, 5, 9})};
                    case "192.168.1.20" -> new InetAddress[]{InetAddress.getByAddress(new byte[]{(byte) 192, (byte) 168, 1, 20})};
                    case "169.254.169.254" -> new InetAddress[]{InetAddress.getByAddress(new byte[]{(byte) 169, (byte) 254, (byte) 169, (byte) 254})};
                    case "::1" -> new InetAddress[]{InetAddress.getByName("::1")};
                    case "rebind.evil.test" -> new InetAddress[]{
                            InetAddress.getByAddress(new byte[]{93, (byte) 184, (byte) 216, 34}),
                            InetAddress.getByAddress(new byte[]{10, 10, 0, 1})
                    };
                    case "hooks.partner.example.com" -> new InetAddress[]{
                            InetAddress.getByAddress(new byte[]{93, (byte) 184, (byte) 216, 34})
                    };
                    default -> throw new IllegalArgumentException("unknown host: " + host);
                });

        // 拦截回环、RFC1918 私网、云元数据、IPv6 本地回环、非 HTTPS 与 DNS 混合内网记录
        assertThrows(ServiceException.class, () -> prodValidator.validate("http://127.0.0.1:9001/webhook"));
        assertThrows(ServiceException.class, () -> prodValidator.validate("https://127.0.0.1/webhook"));
        assertThrows(ServiceException.class, () -> prodValidator.validate("https://10.0.0.8/internal"));
        assertThrows(ServiceException.class, () -> prodValidator.validate("https://172.16.5.9/internal"));
        assertThrows(ServiceException.class, () -> prodValidator.validate("https://192.168.1.20/internal"));
        assertThrows(ServiceException.class, () -> prodValidator.validate("https://169.254.169.254/latest/meta-data/"));
        assertThrows(ServiceException.class, () -> prodValidator.validate("https://localhost/hook"));
        assertThrows(ServiceException.class, () -> prodValidator.validate("https://metadata.google.internal/computeMetadata"));
        assertThrows(ServiceException.class, () -> prodValidator.validate("https://[::1]/hook"));
        assertThrows(ServiceException.class, () -> prodValidator.validate("http://hooks.partner.example.com/events"));
        assertThrows(ServiceException.class, () -> prodValidator.validate("https://rebind.evil.test/events"));
        assertThrows(ServiceException.class, () -> prodValidator.validate("https://user:pass@hooks.partner.example.com/events"));

        // 公网合法 HTTPS 端点放行
        ValidatedOutboundUrl valid = prodValidator.validate("https://hooks.partner.example.com/v1/events");
        assertNotNull(valid);
        assertEquals("hooks.partner.example.com", valid.host());
        assertEquals(443, valid.port());
    }

    @Test
    void eightStageExponentialBackoffWithJitterAndCircuitBreakerWork() {
        long[] expectedBase = new long[]{5L, 300L, 1800L, 7200L, 18000L, 36000L, 36000L};
        for (int attempt = 1; attempt <= 7; attempt++) {
            assertTrue(WebhookBackoffPolicy.hasNextRetry(attempt));
            long base = WebhookBackoffPolicy.baseDelaySeconds(attempt);
            assertEquals(expectedBase[attempt - 1], base);

            long minJitter = WebhookBackoffPolicy.nextDelaySeconds(attempt, -1.0D);
            long maxJitter = WebhookBackoffPolicy.nextDelaySeconds(attempt, 1.0D);
            assertEquals(Math.round(base * 0.85D), minJitter);
            assertEquals(Math.round(base * 1.15D), maxJitter);
        }

        // 第 8 次尝试仍失败后耗尽（不再安排重试）
        assertFalse(WebhookBackoffPolicy.hasNextRetry(8));
        assertEquals(0L, WebhookBackoffPolicy.baseDelaySeconds(8));
        assertEquals(0L, WebhookBackoffPolicy.nextDelaySeconds(8, 0.0D));

        // 连续失败 >= 50 且持续 >= 24h 触发熔断
        LocalDateTime firstFail = LocalDateTime.of(2026, 12, 30, 8, 0, 0);
        assertFalse(WebhookBackoffPolicy.shouldTripCircuitBreaker(49, firstFail, firstFail.plusHours(25)));
        assertFalse(WebhookBackoffPolicy.shouldTripCircuitBreaker(60, firstFail, firstFail.plusHours(23)));
        assertTrue(WebhookBackoffPolicy.shouldTripCircuitBreaker(50, firstFail, firstFail.plusHours(24)));
    }
}
