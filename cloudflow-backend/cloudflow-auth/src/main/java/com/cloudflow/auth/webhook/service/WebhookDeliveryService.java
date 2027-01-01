package com.cloudflow.auth.webhook.service;

import com.cloudflow.auth.webhook.dto.WebhookHeaderItemDTO;
import com.cloudflow.auth.webhook.entity.SysWebhookAttempt;
import com.cloudflow.auth.webhook.entity.SysWebhookEndpoint;
import com.cloudflow.auth.webhook.entity.SysWebhookMessage;
import com.cloudflow.auth.webhook.mapper.SysWebhookAttemptMapper;
import com.cloudflow.auth.webhook.mapper.SysWebhookEndpointMapper;
import com.cloudflow.auth.webhook.mapper.SysWebhookMessageMapper;
import com.cloudflow.auth.webhook.security.SafeOutboundUrlValidator;
import com.cloudflow.auth.webhook.security.ValidatedOutboundUrl;
import com.cloudflow.auth.webhook.security.WebhookBackoffPolicy;
import com.cloudflow.auth.webhook.security.WebhookSecretHelper;
import com.cloudflow.auth.webhook.security.WebhookSignatureUtil;
import com.cloudflow.auth.webhook.vo.WebhookTestPushVO;
import com.cloudflow.common.core.exception.ServiceException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * 出站 Webhook 隔离投递、8 阶退避重试与熔断执行引擎。
 */
@Slf4j
@Service
public class WebhookDeliveryService {

    private static final int MAX_RESPONSE_SNIPPET_LENGTH = 4000;
    private static final int MAX_ERROR_REASON_LENGTH = 480;
    private static final int MAX_CONCURRENCY_UPPER = 20;
    private static final int MIN_TIMEOUT_MS = 1000;
    private static final int MAX_TIMEOUT_MS = 15000;

    private final SysWebhookEndpointMapper endpointMapper;
    private final SysWebhookMessageMapper messageMapper;
    private final SysWebhookAttemptMapper attemptMapper;
    private final SafeOutboundUrlValidator urlValidator;
    private final WebhookSecretHelper secretHelper;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final ConcurrentHashMap<Long, EndpointPermit> endpointPermits = new ConcurrentHashMap<>();

    @Autowired
    public WebhookDeliveryService(
            SysWebhookEndpointMapper endpointMapper,
            SysWebhookMessageMapper messageMapper,
            SysWebhookAttemptMapper attemptMapper,
            SafeOutboundUrlValidator urlValidator,
            WebhookSecretHelper secretHelper,
            ObjectMapper objectMapper) {
        this(endpointMapper, messageMapper, attemptMapper, urlValidator, secretHelper, objectMapper,
                HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(5))
                        .followRedirects(HttpClient.Redirect.NEVER)
                        .build());
    }

    public WebhookDeliveryService(
            SysWebhookEndpointMapper endpointMapper,
            SysWebhookMessageMapper messageMapper,
            SysWebhookAttemptMapper attemptMapper,
            SafeOutboundUrlValidator urlValidator,
            WebhookSecretHelper secretHelper,
            ObjectMapper objectMapper,
            HttpClient httpClient) {
        this.endpointMapper = endpointMapper;
        this.messageMapper = messageMapper;
        this.attemptMapper = attemptMapper;
        this.urlValidator = urlValidator;
        this.secretHelper = secretHelper;
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
    }

    /**
     * 平台领域事件入队出站 Webhook：按租户匹配订阅端点，逐端点写入独立消息队列。
     */
    public int enqueueDomainEvent(Long tenantId, String eventType, String eventId, String payloadJson) {
        if (tenantId == null || eventType == null || eventType.isBlank()) {
            return 0;
        }
        List<SysWebhookEndpoint> endpoints = endpointMapper.selectActiveByTenant(tenantId);
        if (endpoints == null || endpoints.isEmpty()) {
            return 0;
        }
        String safeEventId = (eventId == null || eventId.isBlank())
                ? "evt_" + UUID.randomUUID().toString().replace("-", "")
                : eventId;
        String safePayload = (payloadJson == null || payloadJson.isBlank()) ? "{}" : payloadJson;
        int count = 0;
        for (SysWebhookEndpoint endpoint : endpoints) {
            List<String> subscribed = parseSubscribedEvents(endpoint.getSubscribedEventsJson());
            if (!subscribed.contains(eventType) && !subscribed.contains("*")) {
                continue;
            }
            SysWebhookMessage message = new SysWebhookMessage();
            message.setTenantId(tenantId);
            message.setWebhookUid(WebhookSignatureUtil.generateWebhookUid());
            message.setEndpointId(endpoint.getEndpointId());
            message.setEventType(eventType);
            message.setEventId(safeEventId);
            message.setPayloadJson(safePayload);
            message.setAttemptCount(0);
            message.setCreateBy("system-webhook");
            message.setUpdateBy("system-webhook");
            if ("CIRCUIT_OPEN".equals(endpoint.getStatus())) {
                message.setStatus("CIRCUIT_SKIPPED");
                message.setNextRetryTime(null);
                messageMapper.insertMessage(message);
                count++;
                continue;
            }
            message.setStatus("PENDING");
            message.setNextRetryTime(LocalDateTime.now());
            messageMapper.insertMessage(message);
            count++;
        }
        return count;
    }

    /**
     * 执行单条 Webhook 消息的一次投递尝试（支持常规投递、退避重试和人工重放）。
     */
    public SysWebhookAttempt deliverMessage(SysWebhookMessage message, boolean isReplay, String operator) {
        if (message == null) {
            throw new ServiceException("Webhook 消息不存在", 404);
        }
        SysWebhookEndpoint endpoint = endpointMapper.selectById(message.getTenantId(), message.getEndpointId());
        if (endpoint == null) {
            throw new ServiceException("目标 Webhook 端点不存在或已删除", 404);
        }
        if (!isReplay && !"ACTIVE".equals(endpoint.getStatus())) {
            String nextStatus = "CIRCUIT_OPEN".equals(endpoint.getStatus()) ? "CIRCUIT_SKIPPED" : message.getStatus();
            messageMapper.updateDeliveryState(
                    message.getTenantId(),
                    message.getMsgId(),
                    message.getAttemptCount(),
                    null,
                    nextStatus,
                    message.getLastHttpStatus(),
                    message.getDeliveredTime(),
                    safeOperator(operator));
            return null;
        }

        int maxConcurrency = clampConcurrency(endpoint.getMaxConcurrency());
        Semaphore permit = acquireEndpointSemaphore(endpoint.getEndpointId(), maxConcurrency);
        boolean acquired = false;
        try {
            acquired = permit.tryAcquire(2, TimeUnit.SECONDS);
            if (!acquired) {
                // 单端点并发打满时，延后 5 秒再投递，绝不阻塞其他端点
                LocalDateTime deferred = LocalDateTime.now().plusSeconds(5);
                messageMapper.updateDeliveryState(
                        message.getTenantId(),
                        message.getMsgId(),
                        message.getAttemptCount(),
                        deferred,
                        "RETRYING",
                        message.getLastHttpStatus(),
                        message.getDeliveredTime(),
                        safeOperator(operator));
                return null;
            }

            LocalDateTime now = LocalDateTime.now();
            int nextAttemptNo = (message.getAttemptCount() == null ? 0 : message.getAttemptCount()) + 1;
            long timestampSeconds = Instant.now().getEpochSecond();
            String rawBody = message.getPayloadJson() == null ? "{}" : message.getPayloadJson();

            DispatchOutcome outcome = executeHttpPost(endpoint, message.getWebhookUid(), timestampSeconds, rawBody, now);

            SysWebhookAttempt attempt = new SysWebhookAttempt();
            attempt.setTenantId(message.getTenantId());
            attempt.setMsgId(message.getMsgId());
            attempt.setEndpointId(endpoint.getEndpointId());
            attempt.setAttemptNo(nextAttemptNo);
            attempt.setRequestHeadersJson(outcome.sanitizedHeadersJson());
            attempt.setResponseStatus(outcome.httpStatus());
            attempt.setResponseBodySnippet(truncate(outcome.responseSnippet(), MAX_RESPONSE_SNIPPET_LENGTH));
            attempt.setErrorReason(truncate(outcome.errorReason(), MAX_ERROR_REASON_LENGTH));
            attempt.setDurationMs(outcome.durationMs());
            attempt.setIsReplayFlag(isReplay ? 1 : 0);
            attempt.setAttemptTime(now);
            attempt.setCreateBy(safeOperator(operator));
            attempt.setUpdateBy(safeOperator(operator));
            attemptMapper.insertAttempt(attempt);

            if (outcome.success()) {
                messageMapper.updateDeliveryState(
                        message.getTenantId(),
                        message.getMsgId(),
                        nextAttemptNo,
                        null,
                        "DELIVERED",
                        outcome.httpStatus(),
                        now,
                        safeOperator(operator));
                endpointMapper.recordDeliverySuccess(endpoint.getTenantId(), endpoint.getEndpointId());
            } else {
                String msgStatus;
                LocalDateTime nextRetryTime;
                if (isReplay) {
                    msgStatus = nextAttemptNo >= WebhookBackoffPolicy.MAX_ATTEMPTS ? "EXHAUSTED" : "RETRYING";
                    nextRetryTime = "RETRYING".equals(msgStatus)
                            ? WebhookBackoffPolicy.computeNextRetryTime(now, nextAttemptNo)
                            : null;
                } else if (WebhookBackoffPolicy.hasNextRetry(nextAttemptNo)) {
                    msgStatus = "RETRYING";
                    nextRetryTime = WebhookBackoffPolicy.computeNextRetryTime(now, nextAttemptNo);
                } else {
                    msgStatus = "EXHAUSTED";
                    nextRetryTime = null;
                }
                messageMapper.updateDeliveryState(
                        message.getTenantId(),
                        message.getMsgId(),
                        nextAttemptNo,
                        nextRetryTime,
                        msgStatus,
                        outcome.httpStatus(),
                        message.getDeliveredTime(),
                        safeOperator(operator));

                int failCount = (endpoint.getConsecutiveFailCount() == null ? 0 : endpoint.getConsecutiveFailCount()) + 1;
                LocalDateTime firstFail = endpoint.getFirstFailTime() != null ? endpoint.getFirstFailTime() : now;
                boolean tripCircuit = WebhookBackoffPolicy.shouldTripCircuitBreaker(failCount, firstFail, now);
                String endpointStatus = tripCircuit ? "CIRCUIT_OPEN" : endpoint.getStatus();
                endpointMapper.recordDeliveryFailure(
                        endpoint.getTenantId(),
                        endpoint.getEndpointId(),
                        failCount,
                        firstFail,
                        endpointStatus);
                if (tripCircuit) {
                    log.warn("出站 Webhook 端点触发自动熔断: tenantId={}, endpointId={}, consecutiveFailCount={}",
                            endpoint.getTenantId(), endpoint.getEndpointId(), failCount);
                }
            }
            return attempt;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ServiceException("Webhook 投递线程被中断", 500, ex);
        } finally {
            if (acquired) {
                permit.release();
            }
        }
    }

    /**
     * 发送一次性测试事件并立即返回状态码、签名头与多语言验签参考片段。
     */
    public WebhookTestPushVO dispatchTestRequest(
            SysWebhookEndpoint endpoint,
            String eventType,
            String rawPayloadJson) {
        LocalDateTime now = LocalDateTime.now();
        String webhookId = WebhookSignatureUtil.generateWebhookUid();
        long timestampSeconds = Instant.now().getEpochSecond();
        DispatchOutcome outcome = executeHttpPost(endpoint, webhookId, timestampSeconds, rawPayloadJson, now);

        WebhookTestPushVO vo = new WebhookTestPushVO();
        vo.setEndpointId(endpoint.getEndpointId());
        vo.setEventType(eventType);
        vo.setWebhookId(webhookId);
        vo.setTimestamp(timestampSeconds);
        vo.setSignatureHeader(outcome.signatureHeader());
        vo.setSuccess(outcome.success());
        vo.setHttpStatus(outcome.httpStatus());
        vo.setDurationMs(outcome.durationMs());
        vo.setResponseSnippet(truncate(outcome.responseSnippet(), MAX_RESPONSE_SNIPPET_LENGTH));
        vo.setErrorReason(truncate(outcome.errorReason(), MAX_ERROR_REASON_LENGTH));
        vo.setPayloadJson(rawPayloadJson);
        vo.setJavaVerifySnippet(buildJavaVerifySnippet());
        vo.setNodeVerifySnippet(buildNodeVerifySnippet());
        vo.setPythonVerifySnippet(buildPythonVerifySnippet());
        return vo;
    }

    /**
     * 定时扫描并投递到期待重试的 Webhook 消息（端点并发隔离，单条异常不影响其他消息）。
     */
    @Scheduled(fixedDelay = 10000L)
    public void pollDueDeliveries() {
        try {
            List<SysWebhookMessage> dueList = messageMapper.selectDueDeliveries(LocalDateTime.now(), 50);
            if (dueList == null || dueList.isEmpty()) {
                return;
            }
            for (SysWebhookMessage message : dueList) {
                try {
                    deliverMessage(message, false, "scheduler");
                } catch (RuntimeException ex) {
                    log.warn("定时投递 Webhook 消息失败: msgId={}, endpointId={}, error={}",
                            message.getMsgId(), message.getEndpointId(), ex.getMessage());
                }
            }
        } catch (RuntimeException ex) {
            log.debug("Webhook 定时扫描跳过: {}", ex.getMessage());
        }
    }

    /**
     * 定时清理已过宽限期的旧签名密钥密文。
     */
    @Scheduled(fixedDelay = 60000L)
    public void expirePreviousSecrets() {
        try {
            endpointMapper.clearExpiredPreviousSecrets(LocalDateTime.now());
        } catch (RuntimeException ex) {
            log.debug("清理过期 Webhook 旧密钥跳过: {}", ex.getMessage());
        }
    }

    private DispatchOutcome executeHttpPost(
            SysWebhookEndpoint endpoint,
            String webhookId,
            long timestampSeconds,
            String rawBody,
            LocalDateTime now) {
        long startNano = System.nanoTime();
        String signatureHeader = "";
        Map<String, String> sanitizedHeaders = new LinkedHashMap<>();
        try {
            ValidatedOutboundUrl validated = urlValidator.validate(endpoint.getTargetUrl());
            String activeSecret = secretHelper.decrypt(endpoint.getSecretCipher());
            String previousSecret = secretHelper.decrypt(endpoint.getPreviousSecretCipher());
            signatureHeader = WebhookSignatureUtil.buildSignatureHeader(
                    activeSecret,
                    previousSecret,
                    endpoint.getPreviousSecretExpireTime(),
                    now,
                    webhookId,
                    timestampSeconds,
                    rawBody);

            int timeoutMs = clampTimeout(endpoint.getTimeoutMs());
            HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
                    .uri(validated.uri())
                    .timeout(Duration.ofMillis(timeoutMs))
                    .header("Content-Type", "application/json; charset=UTF-8")
                    .header("User-Agent", "CloudFlow-Webhook/2.0")
                    .header(WebhookSignatureUtil.HEADER_WEBHOOK_ID, webhookId)
                    .header(WebhookSignatureUtil.HEADER_WEBHOOK_TIMESTAMP, String.valueOf(timestampSeconds))
                    .header(WebhookSignatureUtil.HEADER_WEBHOOK_SIGNATURE, signatureHeader);

            sanitizedHeaders.put("Content-Type", "application/json; charset=UTF-8");
            sanitizedHeaders.put(WebhookSignatureUtil.HEADER_WEBHOOK_ID, webhookId);
            sanitizedHeaders.put(WebhookSignatureUtil.HEADER_WEBHOOK_TIMESTAMP, String.valueOf(timestampSeconds));
            sanitizedHeaders.put(WebhookSignatureUtil.HEADER_WEBHOOK_SIGNATURE, maskSignatureForSnapshot(signatureHeader));

            List<WebhookHeaderItemDTO> customHeaders = parseCustomHeaders(endpoint.getCustomHeadersJson());
            for (WebhookHeaderItemDTO header : customHeaders) {
                if (header == null || WebhookSignatureUtil.isReservedHeaderName(header.getKey())) {
                    continue;
                }
                String key = header.getKey().trim();
                String val = header.getValue() == null ? "" : header.getValue().trim();
                reqBuilder.header(key, val);
                sanitizedHeaders.put(key, isSensitiveHeaderKey(key) ? "****" : val);
            }

            HttpRequest request = reqBuilder
                    .POST(HttpRequest.BodyPublishers.ofString(rawBody, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNano);
            int status = response.statusCode();
            boolean success = status >= 200 && status < 300;
            String errorReason = success ? null : "HTTP_STATUS_" + status;
            return new DispatchOutcome(
                    success,
                    status,
                    elapsedMs,
                    response.body(),
                    errorReason,
                    signatureHeader,
                    toJsonSafe(sanitizedHeaders));
        } catch (Exception ex) {
            long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNano);
            return new DispatchOutcome(
                    false,
                    null,
                    elapsedMs,
                    null,
                    ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage(),
                    signatureHeader,
                    toJsonSafe(sanitizedHeaders));
        }
    }

    private Semaphore acquireEndpointSemaphore(Long endpointId, int maxConcurrency) {
        EndpointPermit holder = endpointPermits.compute(endpointId, (key, existing) -> {
            if (existing == null || existing.limit() != maxConcurrency) {
                return new EndpointPermit(maxConcurrency, new Semaphore(maxConcurrency));
            }
            return existing;
        });
        return holder.semaphore();
    }

    private List<String> parseSubscribedEvents(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyList();
        }
        try {
            List<String> list = objectMapper.readValue(json, new TypeReference<List<String>>() { });
            return list == null ? Collections.emptyList() : list;
        } catch (Exception ex) {
            return Collections.emptyList();
        }
    }

    private List<WebhookHeaderItemDTO> parseCustomHeaders(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyList();
        }
        try {
            List<WebhookHeaderItemDTO> list = objectMapper.readValue(json, new TypeReference<List<WebhookHeaderItemDTO>>() { });
            return list == null ? Collections.emptyList() : list;
        } catch (Exception ex) {
            return Collections.emptyList();
        }
    }

    private String toJsonSafe(Map<String, String> map) {
        try {
            return objectMapper.writeValueAsString(map);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private static boolean isSensitiveHeaderKey(String key) {
        String lower = key.toLowerCase(Locale.ROOT);
        Set<String> sensitiveFragments = Set.of("auth", "token", "secret", "key", "password", "cookie");
        for (String fragment : sensitiveFragments) {
            if (lower.contains(fragment)) {
                return true;
            }
        }
        return false;
    }

    private static String maskSignatureForSnapshot(String signatureHeader) {
        if (signatureHeader == null || signatureHeader.isBlank()) {
            return "";
        }
        String[] parts = signatureHeader.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                sb.append(' ');
            }
            String part = parts[i];
            if (part.length() > 12) {
                sb.append(part, 0, 8).append("****").append(part.substring(part.length() - 4));
            } else {
                sb.append("v1,****");
            }
        }
        return sb.toString();
    }

    private static int clampTimeout(Integer timeoutMs) {
        if (timeoutMs == null) {
            return 10000;
        }
        return Math.max(MIN_TIMEOUT_MS, Math.min(MAX_TIMEOUT_MS, timeoutMs));
    }

    private static int clampConcurrency(Integer maxConcurrency) {
        if (maxConcurrency == null) {
            return 5;
        }
        return Math.max(1, Math.min(MAX_CONCURRENCY_UPPER, maxConcurrency));
    }

    private static String truncate(String text, int maxLen) {
        if (text == null || text.length() <= maxLen) {
            return text;
        }
        return text.substring(0, maxLen);
    }

    private static String safeOperator(String operator) {
        return (operator == null || operator.isBlank()) ? "system" : operator;
    }

    private static String buildJavaVerifySnippet() {
        return "// Java Standard Webhooks HMAC-SHA256 验签示例\n"
                + "byte[] key = Base64.getDecoder().decode(secret.replace(\"whsec_\", \"\"));\n"
                + "String signed = webhookId + \".\" + webhookTimestamp + \".\" + rawBody;\n"
                + "Mac mac = Mac.getInstance(\"HmacSHA256\");\n"
                + "mac.init(new SecretKeySpec(key, \"HmacSHA256\"));\n"
                + "String expected = \"v1,\" + Base64.getEncoder().encodeToString(mac.doFinal(signed.getBytes(UTF_8)));\n"
                + "boolean ok = Arrays.stream(signatureHeader.split(\"\\\\s+\"))\n"
                + "    .anyMatch(sig -> MessageDigest.isEqual(expected.getBytes(UTF_8), sig.getBytes(UTF_8)));";
    }

    private static String buildNodeVerifySnippet() {
        return "// Node.js Standard Webhooks HMAC-SHA256 验签示例\n"
                + "import crypto from 'node:crypto';\n"
                + "const key = Buffer.from(secret.replace(/^whsec_/, ''), 'base64');\n"
                + "const expected = 'v1,' + crypto.createHmac('sha256', key)\n"
                + "  .update(`${webhookId}.${webhookTimestamp}.${rawBody}`).digest('base64');\n"
                + "const ok = signatureHeader.split(/\\s+/).some((sig) =>\n"
                + "  sig.length === expected.length && crypto.timingSafeEqual(Buffer.from(sig), Buffer.from(expected)));";
    }

    private static String buildPythonVerifySnippet() {
        return "# Python Standard Webhooks HMAC-SHA256 验签示例\n"
                + "import base64, hashlib, hmac\n"
                + "key = base64.b64decode(secret.removeprefix('whsec_'))\n"
                + "signed = f\"{webhook_id}.{webhook_timestamp}.{raw_body}\".encode('utf-8')\n"
                + "expected = 'v1,' + base64.b64encode(hmac.new(key, signed, hashlib.sha256).digest()).decode('ascii')\n"
                + "ok = any(hmac.compare_digest(expected, sig) for sig in signature_header.split())";
    }

    private record EndpointPermit(int limit, Semaphore semaphore) {
    }

    private record DispatchOutcome(
            boolean success,
            Integer httpStatus,
            long durationMs,
            String responseSnippet,
            String errorReason,
            String signatureHeader,
            String sanitizedHeadersJson) {
    }
}
