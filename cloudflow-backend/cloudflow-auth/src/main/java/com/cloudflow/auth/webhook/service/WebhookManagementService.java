package com.cloudflow.auth.webhook.service;

import com.cloudflow.auth.webhook.dto.WebhookEndpointSaveDTO;
import com.cloudflow.auth.webhook.dto.WebhookEndpointStatusDTO;
import com.cloudflow.auth.webhook.dto.WebhookHeaderItemDTO;
import com.cloudflow.auth.webhook.dto.WebhookReplayWindowDTO;
import com.cloudflow.auth.webhook.dto.WebhookSecretRotateDTO;
import com.cloudflow.auth.webhook.dto.WebhookTestPushDTO;
import com.cloudflow.auth.webhook.entity.SysWebhookAttempt;
import com.cloudflow.auth.webhook.entity.SysWebhookEndpoint;
import com.cloudflow.auth.webhook.entity.SysWebhookMessage;
import com.cloudflow.auth.webhook.mapper.SysWebhookAttemptMapper;
import com.cloudflow.auth.webhook.mapper.SysWebhookEndpointMapper;
import com.cloudflow.auth.webhook.mapper.SysWebhookMessageMapper;
import com.cloudflow.auth.webhook.security.SafeOutboundUrlValidator;
import com.cloudflow.auth.webhook.security.WebhookSecretHelper;
import com.cloudflow.auth.webhook.security.WebhookSignatureUtil;
import com.cloudflow.auth.webhook.vo.WebhookAttemptVO;
import com.cloudflow.auth.webhook.vo.WebhookEndpointCreateVO;
import com.cloudflow.auth.webhook.vo.WebhookEndpointVO;
import com.cloudflow.auth.webhook.vo.WebhookMessageVO;
import com.cloudflow.auth.webhook.vo.WebhookReplayResultVO;
import com.cloudflow.auth.webhook.vo.WebhookSecretRotateVO;
import com.cloudflow.auth.webhook.vo.WebhookTestPushVO;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.utils.SecurityUtils;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 出站 Webhook 端点治理、双密钥平滑轮换、测试推送与故障窗口重放服务。
 */
@Service
@RequiredArgsConstructor
public class WebhookManagementService {

    private static final int MAX_REPLAY_DAYS = 7;
    private static final int MAX_REPLAY_LIMIT = 5000;
    private static final Set<String> ALLOWED_ENDPOINT_STATUS = Set.of("ACTIVE", "DISABLED");

    private final SysWebhookEndpointMapper endpointMapper;
    private final SysWebhookMessageMapper messageMapper;
    private final SysWebhookAttemptMapper attemptMapper;
    private final SafeOutboundUrlValidator urlValidator;
    private final WebhookSecretHelper secretHelper;
    private final WebhookDeliveryService deliveryService;
    private final ObjectMapper objectMapper;

    public List<WebhookEndpointVO> listEndpoints(String keyword, String status) {
        Long tenantId = requireTenantId();
        List<SysWebhookEndpoint> list = endpointMapper.selectByTenant(tenantId, keyword, status);
        List<WebhookEndpointVO> result = new ArrayList<>();
        if (list != null) {
            for (SysWebhookEndpoint item : list) {
                result.add(toEndpointVO(item));
            }
        }
        return result;
    }

    public WebhookEndpointVO getEndpoint(Long endpointId) {
        SysWebhookEndpoint endpoint = requireEndpoint(endpointId);
        return toEndpointVO(endpoint);
    }

    @Transactional(rollbackFor = Exception.class)
    public WebhookEndpointCreateVO createEndpoint(WebhookEndpointSaveDTO dto) {
        Long tenantId = requireTenantId();
        String operator = currentOperator();
        urlValidator.validate(dto.getTargetUrl());
        List<WebhookHeaderItemDTO> cleanHeaders = validateCustomHeaders(dto.getCustomHeaders());
        List<String> cleanEvents = normalizeEvents(dto.getSubscribedEvents());

        String plainSecret = WebhookSignatureUtil.generateSecret();
        SysWebhookEndpoint entity = new SysWebhookEndpoint();
        entity.setTenantId(tenantId);
        entity.setEndpointName(dto.getEndpointName().trim());
        entity.setDescription(dto.getDescription() == null ? "" : dto.getDescription().trim());
        entity.setTargetUrl(dto.getTargetUrl().trim());
        entity.setSubscribedEventsJson(toJson(cleanEvents));
        entity.setCustomHeadersJson(toJson(cleanHeaders));
        entity.setSecretCipher(secretHelper.encrypt(plainSecret));
        entity.setTimeoutMs(dto.getTimeoutMs() == null ? 10000 : dto.getTimeoutMs());
        entity.setMaxConcurrency(dto.getMaxConcurrency() == null ? 5 : dto.getMaxConcurrency());
        entity.setConsecutiveFailCount(0);
        entity.setStatus("ACTIVE");
        entity.setCreateBy(operator);
        entity.setUpdateBy(operator);
        endpointMapper.insertEndpoint(entity);

        SysWebhookEndpoint saved = endpointMapper.selectById(tenantId, entity.getEndpointId());
        WebhookEndpointCreateVO result = new WebhookEndpointCreateVO();
        result.setEndpoint(toEndpointVO(saved == null ? entity : saved));
        result.setPlainSecret(plainSecret);
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public WebhookEndpointVO updateEndpoint(Long endpointId, WebhookEndpointSaveDTO dto) {
        SysWebhookEndpoint existing = requireEndpoint(endpointId);
        urlValidator.validate(dto.getTargetUrl());
        List<WebhookHeaderItemDTO> cleanHeaders = validateCustomHeaders(dto.getCustomHeaders());
        List<String> cleanEvents = normalizeEvents(dto.getSubscribedEvents());

        existing.setEndpointName(dto.getEndpointName().trim());
        existing.setDescription(dto.getDescription() == null ? "" : dto.getDescription().trim());
        existing.setTargetUrl(dto.getTargetUrl().trim());
        existing.setSubscribedEventsJson(toJson(cleanEvents));
        existing.setCustomHeadersJson(toJson(cleanHeaders));
        existing.setTimeoutMs(dto.getTimeoutMs() == null ? 10000 : dto.getTimeoutMs());
        existing.setMaxConcurrency(dto.getMaxConcurrency() == null ? 5 : dto.getMaxConcurrency());
        existing.setVersion(dto.getVersion());
        existing.setUpdateBy(currentOperator());

        int updated = endpointMapper.updateEndpoint(existing);
        if (updated <= 0) {
            throw new ServiceException("端点配置已被他人修改，请刷新后重试", 409);
        }
        return toEndpointVO(requireEndpoint(endpointId));
    }

    @Transactional(rollbackFor = Exception.class)
    public WebhookEndpointVO changeEndpointStatus(Long endpointId, WebhookEndpointStatusDTO dto) {
        SysWebhookEndpoint existing = requireEndpoint(endpointId);
        String targetStatus = dto.getStatus() == null ? "" : dto.getStatus().trim().toUpperCase();
        if (!ALLOWED_ENDPOINT_STATUS.contains(targetStatus)) {
            throw new ServiceException("仅支持切换端点状态为 ACTIVE 或 DISABLED", 400);
        }
        int updated = endpointMapper.updateStatus(
                existing.getTenantId(),
                endpointId,
                targetStatus,
                dto.getVersion(),
                currentOperator());
        if (updated <= 0) {
            throw new ServiceException("端点状态更新冲突，请刷新后重试", 409);
        }
        return toEndpointVO(requireEndpoint(endpointId));
    }

    @Audit(name = "停用出站Webhook端点", spel = "#endpointId", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public WebhookEndpointVO disableEndpoint(Long endpointId, Integer version) {
        WebhookEndpointStatusDTO dto = new WebhookEndpointStatusDTO();
        dto.setStatus("DISABLED");
        dto.setVersion(version);
        return changeEndpointStatus(endpointId, dto);
    }

    @Audit(name = "删除出站Webhook端点", spel = "#endpointId", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteEndpoint(Long endpointId) {
        SysWebhookEndpoint existing = requireEndpoint(endpointId);
        int affected = endpointMapper.softDelete(existing.getTenantId(), endpointId, currentOperator());
        if (affected <= 0) {
            throw new ServiceException("删除 Webhook 端点失败", 500);
        }
    }

    @Audit(name = "轮换出站Webhook签名密钥", spel = "#endpointId", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public WebhookSecretRotateVO rotateSecret(Long endpointId, WebhookSecretRotateDTO dto) {
        SysWebhookEndpoint existing = requireEndpoint(endpointId);
        int graceHours = (dto == null || dto.getGraceHours() == null) ? 24 : dto.getGraceHours();
        if (graceHours < 1 || graceHours > 168) {
            throw new ServiceException("旧密钥宽限期必须在 1 到 168 小时之间", 400);
        }
        String newPlainSecret = WebhookSignatureUtil.generateSecret();
        String newCipher = secretHelper.encrypt(newPlainSecret);
        LocalDateTime expireTime = LocalDateTime.now().plusHours(graceHours);

        int updated = endpointMapper.updateRotatedSecret(
                existing.getTenantId(),
                endpointId,
                newCipher,
                existing.getSecretCipher(),
                expireTime,
                currentOperator());
        if (updated <= 0) {
            throw new ServiceException("轮换 Webhook 密钥失败", 500);
        }
        WebhookSecretRotateVO vo = new WebhookSecretRotateVO();
        vo.setEndpointId(endpointId);
        vo.setPlainSecret(newPlainSecret);
        vo.setSecretMasked(WebhookSignatureUtil.maskSecret(newPlainSecret));
        vo.setGraceHours(graceHours);
        vo.setPreviousSecretExpireTime(expireTime);
        return vo;
    }

    public WebhookTestPushVO sendTestEvent(Long endpointId, WebhookTestPushDTO dto) {
        SysWebhookEndpoint endpoint = requireEndpoint(endpointId);
        urlValidator.validate(endpoint.getTargetUrl());
        List<String> subscribed = parseSubscribedEvents(endpoint.getSubscribedEventsJson());
        String eventType = (dto != null && dto.getEventType() != null && !dto.getEventType().isBlank())
                ? dto.getEventType().trim()
                : (subscribed.isEmpty() ? "system.webhook.ping" : subscribed.get(0));
        String payloadJson;
        if (dto != null && dto.getSamplePayloadJson() != null && !dto.getSamplePayloadJson().isBlank()) {
            validateJsonString(dto.getSamplePayloadJson());
            payloadJson = dto.getSamplePayloadJson().trim();
        } else {
            Map<String, Object> sample = new LinkedHashMap<>();
            sample.put("eventType", eventType);
            sample.put("test", Boolean.TRUE);
            sample.put("tenantId", endpoint.getTenantId());
            sample.put("endpointId", endpoint.getEndpointId());
            sample.put("sentAt", LocalDateTime.now().toString());
            sample.put("message", "CloudFlow Pro Webhook 连通性与签名测试包");
            payloadJson = toJson(sample);
        }
        return deliveryService.dispatchTestRequest(endpoint, eventType, payloadJson);
    }

    public PageResult<WebhookMessageVO> listMessages(
            Long endpointId,
            String eventType,
            String status,
            PageQuery pageQuery) {
        Long tenantId = requireTenantId();
        int pageNum = (pageQuery == null || pageQuery.getPageNum() == null || pageQuery.getPageNum() < 1)
                ? 1 : pageQuery.getPageNum();
        int pageSize = (pageQuery == null || pageQuery.getPageSize() == null || pageQuery.getPageSize() < 1)
                ? 20 : Math.min(pageQuery.getPageSize(), 100);
        int offset = (pageNum - 1) * pageSize;

        long total = messageMapper.countPage(tenantId, endpointId, eventType, status);
        if (total <= 0L) {
            return PageResult.empty(pageNum, pageSize);
        }
        List<SysWebhookMessage> rows = messageMapper.selectPage(tenantId, endpointId, eventType, status, offset, pageSize);
        List<SysWebhookEndpoint> endpoints = endpointMapper.selectByTenant(tenantId, null, null);
        Map<Long, String> endpointNameMap = new LinkedHashMap<>();
        if (endpoints != null) {
            for (SysWebhookEndpoint ep : endpoints) {
                endpointNameMap.put(ep.getEndpointId(), ep.getEndpointName());
            }
        }
        List<WebhookMessageVO> items = new ArrayList<>();
        for (SysWebhookMessage row : rows) {
            items.add(toMessageVO(row, endpointNameMap.get(row.getEndpointId())));
        }
        return PageResult.of(items, total, pageNum, pageSize);
    }

    public List<WebhookAttemptVO> listAttempts(Long msgId) {
        Long tenantId = requireTenantId();
        SysWebhookMessage message = messageMapper.selectById(tenantId, msgId);
        if (message == null) {
            throw new ServiceException("Webhook 投递消息不存在", 404);
        }
        List<SysWebhookAttempt> attempts = attemptMapper.selectByMessageId(tenantId, msgId);
        List<WebhookAttemptVO> result = new ArrayList<>();
        if (attempts != null) {
            for (SysWebhookAttempt attempt : attempts) {
                result.add(toAttemptVO(attempt));
            }
        }
        return result;
    }

    public WebhookAttemptVO replaySingleMessage(Long msgId) {
        Long tenantId = requireTenantId();
        SysWebhookMessage message = messageMapper.selectById(tenantId, msgId);
        if (message == null) {
            throw new ServiceException("Webhook 投递消息不存在", 404);
        }
        SysWebhookAttempt attempt = deliveryService.deliverMessage(message, true, currentOperator());
        if (attempt == null) {
            throw new ServiceException("重放未能立即执行，请确认端点状态与并发额度", 409);
        }
        return toAttemptVO(attempt);
    }

    @Transactional(rollbackFor = Exception.class)
    public WebhookReplayResultVO replayByWindow(Long endpointId, WebhookReplayWindowDTO dto) {
        SysWebhookEndpoint endpoint = requireEndpoint(endpointId);
        if (dto.getStartTime().isAfter(dto.getEndTime())) {
            throw new ServiceException("重放开始时间不能晚于结束时间", 400);
        }
        long hours = Duration.between(dto.getStartTime(), dto.getEndTime()).toHours();
        if (hours > MAX_REPLAY_DAYS * 24L) {
            throw new ServiceException("按时间窗批量重放最多支持 7 天跨度", 400);
        }
        LocalDateTime earliestAllowed = LocalDateTime.now().minusDays(MAX_REPLAY_DAYS);
        if (dto.getStartTime().isBefore(earliestAllowed)) {
            throw new ServiceException("批量重放起始时间最多回溯 7 天", 400);
        }
        int limit = dto.getLimit() == null ? 500 : Math.min(dto.getLimit(), MAX_REPLAY_LIMIT);
        List<String> targetStatuses = (dto.getStatuses() == null || dto.getStatuses().isEmpty())
                ? List.of("RETRYING", "EXHAUSTED", "CIRCUIT_SKIPPED")
                : dto.getStatuses();

        List<SysWebhookMessage> candidates = messageMapper.selectByReplayWindow(
                endpoint.getTenantId(),
                endpointId,
                dto.getStartTime(),
                dto.getEndTime(),
                targetStatuses,
                limit);
        int replayed = 0;
        int skipped = 0;
        LocalDateTime now = LocalDateTime.now();
        String operator = currentOperator();
        if (candidates != null) {
            for (SysWebhookMessage msg : candidates) {
                if ("DELIVERED".equals(msg.getStatus()) && (dto.getStatuses() == null || !dto.getStatuses().contains("DELIVERED"))) {
                    skipped++;
                    continue;
                }
                messageMapper.updateDeliveryState(
                        msg.getTenantId(),
                        msg.getMsgId(),
                        0,
                        now,
                        "PENDING",
                        msg.getLastHttpStatus(),
                        msg.getDeliveredTime(),
                        operator);
                replayed++;
            }
        }
        WebhookReplayResultVO result = new WebhookReplayResultVO();
        result.setEndpointId(endpointId);
        result.setReplayedCount(replayed);
        result.setSkippedCount(skipped);
        result.setMessage("已将 " + replayed + " 条历史消息重新加入投递队列，将使用最新时间戳重新签名补发");
        return result;
    }

    private SysWebhookEndpoint requireEndpoint(Long endpointId) {
        Long tenantId = requireTenantId();
        SysWebhookEndpoint endpoint = endpointMapper.selectById(tenantId, endpointId);
        if (endpoint == null) {
            throw new ServiceException("出站 Webhook 端点不存在", 404);
        }
        return endpoint;
    }

    private List<WebhookHeaderItemDTO> validateCustomHeaders(List<WebhookHeaderItemDTO> headers) {
        if (headers == null || headers.isEmpty()) {
            return Collections.emptyList();
        }
        if (headers.size() > 20) {
            throw new ServiceException("自定义请求头最多配置 20 项", 400);
        }
        List<WebhookHeaderItemDTO> clean = new ArrayList<>();
        for (WebhookHeaderItemDTO item : headers) {
            if (item == null || item.getKey() == null || item.getKey().isBlank()) {
                continue;
            }
            String key = item.getKey().trim();
            if (WebhookSignatureUtil.isReservedHeaderName(key)) {
                throw new ServiceException("禁止覆写系统保留请求头或 webhook-* 命名空间: " + key, 400);
            }
            WebhookHeaderItemDTO normalized = new WebhookHeaderItemDTO();
            normalized.setKey(key);
            normalized.setValue(item.getValue() == null ? "" : item.getValue().trim());
            clean.add(normalized);
        }
        return clean;
    }

    private List<String> normalizeEvents(List<String> events) {
        if (events == null || events.isEmpty()) {
            throw new ServiceException("请至少订阅一个领域事件", 400);
        }
        List<String> clean = new ArrayList<>();
        for (String event : events) {
            if (event != null && !event.isBlank()) {
                String trimmed = event.trim();
                if (!clean.contains(trimmed)) {
                    clean.add(trimmed);
                }
            }
        }
        if (clean.isEmpty()) {
            throw new ServiceException("请至少订阅一个有效领域事件", 400);
        }
        return clean;
    }

    private void validateJsonString(String rawJson) {
        try {
            objectMapper.readTree(rawJson);
        } catch (Exception ex) {
            throw new ServiceException("测试载荷必须为合法 JSON 字符串", 400);
        }
    }

    private WebhookEndpointVO toEndpointVO(SysWebhookEndpoint entity) {
        WebhookEndpointVO vo = new WebhookEndpointVO();
        vo.setEndpointId(entity.getEndpointId());
        vo.setEndpointName(entity.getEndpointName());
        vo.setDescription(entity.getDescription());
        vo.setTargetUrl(entity.getTargetUrl());
        vo.setSubscribedEvents(parseSubscribedEvents(entity.getSubscribedEventsJson()));
        vo.setCustomHeaders(parseCustomHeaders(entity.getCustomHeadersJson()));
        vo.setSecretMasked(secretHelper.maskFromCipher(entity.getSecretCipher()));
        boolean hasPrev = entity.getPreviousSecretCipher() != null
                && !entity.getPreviousSecretCipher().isBlank()
                && entity.getPreviousSecretExpireTime() != null
                && LocalDateTime.now().isBefore(entity.getPreviousSecretExpireTime());
        vo.setHasPreviousSecret(hasPrev);
        vo.setPreviousSecretExpireTime(hasPrev ? entity.getPreviousSecretExpireTime() : null);
        vo.setTimeoutMs(entity.getTimeoutMs());
        vo.setMaxConcurrency(entity.getMaxConcurrency());
        vo.setConsecutiveFailCount(entity.getConsecutiveFailCount());
        vo.setFirstFailTime(entity.getFirstFailTime());
        vo.setStatus(entity.getStatus());
        vo.setVersion(entity.getVersion());
        vo.setCreateBy(entity.getCreateBy());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }

    private WebhookMessageVO toMessageVO(SysWebhookMessage entity, String endpointName) {
        WebhookMessageVO vo = new WebhookMessageVO();
        vo.setMsgId(entity.getMsgId());
        vo.setWebhookUid(entity.getWebhookUid());
        vo.setEndpointId(entity.getEndpointId());
        vo.setEndpointName(endpointName == null ? "端点 #" + entity.getEndpointId() : endpointName);
        vo.setEventType(entity.getEventType());
        vo.setEventId(entity.getEventId());
        vo.setPayloadJson(entity.getPayloadJson());
        vo.setAttemptCount(entity.getAttemptCount());
        vo.setNextRetryTime(entity.getNextRetryTime());
        vo.setStatus(entity.getStatus());
        vo.setLastHttpStatus(entity.getLastHttpStatus());
        vo.setDeliveredTime(entity.getDeliveredTime());
        vo.setCreateTime(entity.getCreateTime());
        return vo;
    }

    private WebhookAttemptVO toAttemptVO(SysWebhookAttempt entity) {
        WebhookAttemptVO vo = new WebhookAttemptVO();
        vo.setAttemptId(entity.getAttemptId());
        vo.setMsgId(entity.getMsgId());
        vo.setEndpointId(entity.getEndpointId());
        vo.setAttemptNo(entity.getAttemptNo());
        vo.setRequestHeadersJson(entity.getRequestHeadersJson());
        vo.setResponseStatus(entity.getResponseStatus());
        vo.setResponseBodySnippet(entity.getResponseBodySnippet());
        vo.setErrorReason(entity.getErrorReason());
        vo.setDurationMs(entity.getDurationMs());
        vo.setReplayFlag(Integer.valueOf(1).equals(entity.getIsReplayFlag()));
        vo.setAttemptTime(entity.getAttemptTime());
        return vo;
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

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new ServiceException("Webhook 配置序列化失败", 500, ex);
        }
    }

    private Long requireTenantId() {
        Long tenantId = SecurityUtils.getTenantId();
        if (tenantId == null || tenantId <= 0L) {
            throw new ServiceException("缺少有效租户上下文", 401);
        }
        return tenantId;
    }

    private String currentOperator() {
        String username = SecurityUtils.getUsername();
        return (username == null || username.isBlank()) ? "system" : username;
    }
}
