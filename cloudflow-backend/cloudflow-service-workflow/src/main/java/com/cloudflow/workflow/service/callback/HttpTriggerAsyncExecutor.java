package com.cloudflow.workflow.service.callback;

import com.cloudflow.workflow.domain.entity.WfDeadLetter;
import com.cloudflow.workflow.mapper.WfDeadLetterMapper;
import com.cloudflow.workflow.service.integration.WorkflowSecretVaultService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * 外部 HTTP 触发器异步执行器：严格在数据库事务与分布式锁之外执行，失败自动入复合唯一键死信队列。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HttpTriggerAsyncExecutor {

    private final WfDeadLetterMapper deadLetterMapper;
    private final WorkflowSecretVaultService secretVaultService;
    private final ObjectMapper objectMapper;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    @Async("httpTriggerExecutor")
    public void executeAsync(Long tenantId, String instanceId, String nodeKey, int attemptNo,
                             String method, String url, String secretAlias, Map<String, String> headers,
                             String body, int timeoutMs, String failurePolicy) {
        try {
            sendHttp(method, url, secretAlias, headers, body, timeoutMs);
            log.info("[HttpTrigger] 外调成功 instanceId={} nodeKey={} url={}", instanceId, nodeKey, url);
        } catch (Exception ex) {
            log.warn("[HttpTrigger] 外调失败 instanceId={} nodeKey={} err={}", instanceId, nodeKey, ex.getMessage());
            if (!"IGNORE".equalsIgnoreCase(failurePolicy)) {
                persistDeadLetter(tenantId, instanceId, nodeKey, attemptNo, method, url, secretAlias, headers, body, ex.getMessage());
            }
        }
    }

    public void replayFromDeadLetter(WfDeadLetter dlq) throws Exception {
        Map<String, Object> payload = objectMapper.readValue(dlq.getPayloadJson(), new TypeReference<Map<String, Object>>() {});
        String method = String.valueOf(payload.getOrDefault("method", "POST"));
        String url = String.valueOf(payload.getOrDefault("url", dlq.getStreamKey()));
        String secretAlias = payload.get("secretAlias") != null ? String.valueOf(payload.get("secretAlias")) : null;
        String body = payload.get("body") != null ? String.valueOf(payload.get("body")) : "";
        Map<String, String> headers = new LinkedHashMap<>();
        Object rawHeaders = payload.get("headers");
        if (rawHeaders instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    headers.put(String.valueOf(entry.getKey()), String.valueOf(entry.getValue()));
                }
            }
        }
        sendHttp(method, url, secretAlias, headers, body, 5000);
    }

    public void sendHttp(String method, String url, String secretAlias,
                         Map<String, String> headers, String body, int timeoutMs) throws Exception {
        if (url == null || (!url.startsWith("http://") && !url.startsWith("https://"))) {
            throw new IllegalArgumentException("HTTP 触发器 URL 必须以 http:// 或 https:// 开头");
        }
        URI targetUri = URI.create(url.trim());
        validateOutboundHostSafe(targetUri);
        String normalizedMethod = method == null ? "POST" : method.trim().toUpperCase(Locale.ROOT);
        int effectiveTimeout = Math.max(1000, Math.min(timeoutMs, 15_000));
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(targetUri)
                .timeout(Duration.ofMillis(effectiveTimeout))
                .header("Content-Type", "application/json; charset=UTF-8");

        if (headers != null) {
            for (Map.Entry<String, String> entry : headers.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    builder.header(entry.getKey(), entry.getValue());
                }
            }
        }
        if (secretAlias != null && !secretAlias.isBlank()) {
            String secret = secretVaultService.resolveAlias(secretAlias);
            if (secret != null && !secret.isBlank()) {
                builder.header("Authorization", secret.startsWith("Bearer ") ? secret : "Bearer " + secret);
            }
        }
        HttpRequest.BodyPublisher publisher = "GET".equals(normalizedMethod) || "DELETE".equals(normalizedMethod)
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body != null ? body : "{}", StandardCharsets.UTF_8);
        builder.method(normalizedMethod, publisher);

        HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() >= 400) {
            throw new IllegalStateException("HTTP 状态码 " + response.statusCode() + ": " + response.body());
        }
    }

    static void validateOutboundHostSafe(URI uri) throws Exception {
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("HTTP 触发器目标主机不能为空");
        }
        String normalized = host.trim().toLowerCase(Locale.ROOT);
        if ("localhost".equals(normalized) || normalized.endsWith(".localhost")
                || normalized.endsWith(".internal") || "metadata.google.internal".equals(normalized)) {
            throw new SecurityException("安全拦截：禁止向本地或内部保留主机发起 HTTP 触发器请求: " + host);
        }
        InetAddress[] addresses = InetAddress.getAllByName(host);
        for (InetAddress address : addresses) {
            if (address.isAnyLocalAddress()
                    || address.isLoopbackAddress()
                    || address.isLinkLocalAddress()
                    || address.isSiteLocalAddress()
                    || address.isMulticastAddress()) {
                throw new SecurityException("安全拦截：禁止向内网或回环地址发起 HTTP 触发器请求: " + host);
            }
        }
    }

    private void persistDeadLetter(Long tenantId, String instanceId, String nodeKey, int attemptNo,
                                   String method, String url, String secretAlias, Map<String, String> headers,
                                   String body, String error) {
        String dedupKey = nodeKey + ":" + Math.max(1, attemptNo);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("method", method);
        payload.put("url", url);
        payload.put("secretAlias", secretAlias);
        payload.put("headers", headers != null ? headers : Map.of());
        payload.put("body", body);
        try {
            WfDeadLetter existing = deadLetterMapper.selectByCompositeKey(tenantId, "HTTP_TRIGGER", instanceId, dedupKey);
            if (existing != null) {
                existing.setRetryCount((existing.getRetryCount() == null ? 0 : existing.getRetryCount()) + 1);
                existing.setLastError(error);
                existing.setStatus("PENDING");
                existing.setUpdateTime(LocalDateTime.now());
                deadLetterMapper.updateById(existing);
                return;
            }
            WfDeadLetter dlq = new WfDeadLetter();
            dlq.setTenantId(tenantId);
            dlq.setSourceType("HTTP_TRIGGER");
            dlq.setStreamKey(url.length() > 128 ? url.substring(0, 128) : url);
            dlq.setInstanceId(instanceId);
            dlq.setNodeKey(nodeKey);
            dlq.setDedupKey(dedupKey);
            dlq.setPayloadJson(objectMapper.writeValueAsString(payload));
            dlq.setRetryCount(1);
            dlq.setLastError(error);
            dlq.setStatus("PENDING");
            dlq.setCreateTime(LocalDateTime.now());
            dlq.setUpdateTime(LocalDateTime.now());
            deadLetterMapper.insert(dlq);
        } catch (Exception ex) {
            log.error("[HttpTrigger] 写入外调死信失败 instanceId={} nodeKey={} err={}", instanceId, nodeKey, ex.getMessage());
        }
    }
}
