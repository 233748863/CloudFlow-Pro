package com.cloudflow.workflow.service.callback;

import com.cloudflow.common.event.core.BusinessEventConsumer;
import com.cloudflow.common.event.core.BusinessEventEnvelope;
import com.cloudflow.common.redis.core.RedisStreamUtil;
import com.cloudflow.common.workflow.callback.domain.ApprovalResultDTO;
import com.cloudflow.workflow.domain.entity.WfAlert;
import com.cloudflow.workflow.domain.entity.WfDeadLetter;
import com.cloudflow.workflow.domain.enums.AlertCategory;
import com.cloudflow.workflow.mapper.WfAlertMapper;
import com.cloudflow.workflow.mapper.WfDeadLetterMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 事务发件箱到业务 Redis Stream 的可靠中继器，投递失败自动转入 wf_dead_letter 并产生根因告警。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CallbackStreamRelay implements BusinessEventConsumer {

    private final RedisStreamUtil redisStreamUtil;
    private final WfDeadLetterMapper deadLetterMapper;
    private final WfAlertMapper alertMapper;
    private final ObjectMapper objectMapper;

    @Override
    public String eventType() {
        return OutboxLifecyclePublisher.EVENT_TYPE_APPROVAL_CALLBACK;
    }

    @Override
    public void consume(BusinessEventEnvelope envelope) throws Exception {
        JsonNode root = objectMapper.readTree(envelope.getPayload());
        String streamKey = root.path("streamKey").asText("");
        JsonNode callbackNode = root.path("callback");
        if (streamKey.isBlank() || callbackNode.isMissingNode()) {
            log.warn("[CallbackRelay] 忽略无效回调事件 eventId={}", envelope.getEventId());
            return;
        }
        ApprovalResultDTO dto = objectMapper.treeToValue(callbackNode, ApprovalResultDTO.class);
        try {
            deliverToStream(streamKey, dto);
        } catch (Exception ex) {
            log.error("[CallbackRelay] 投递业务 Stream 失败 stream={} instanceId={} err={}",
                    streamKey, dto.getProcessInstanceId(), ex.getMessage());
            recordDeadLetter(envelope.getTenantId(), streamKey, dto, envelope.getEventId(), ex.getMessage());
            throw ex;
        }
    }

    public void deliverToStream(String streamKey, ApprovalResultDTO dto) {
        Map<String, String> message = new LinkedHashMap<>();
        putIfPresent(message, "eventId", dto.getEventId());
        putIfPresent(message, "tenantId", dto.getTenantId());
        putIfPresent(message, "processInstanceId", dto.getProcessInstanceId());
        putIfPresent(message, "businessNo", dto.getBusinessNo());
        putIfPresent(message, "businessType", dto.getBusinessType());
        putIfPresent(message, "businessId", dto.getBusinessId());
        putIfPresent(message, "approvalResult", dto.getApprovalResult());
        putIfPresent(message, "approverId", dto.getApproverId());
        putIfPresent(message, "approverName", dto.getApproverName());
        putIfPresent(message, "approvalComment", dto.getApprovalComment());
        putIfPresent(message, "terminalReason", dto.getTerminalReason());
        putIfPresent(message, "approvalTime", dto.getApprovalTime() != null ? dto.getApprovalTime() : System.currentTimeMillis());
        if (dto.getCallbackContext() != null && !dto.getCallbackContext().isEmpty()) {
            Object oaToken = dto.getCallbackContext().get("oaRequestToken");
            if (oaToken != null && !String.valueOf(oaToken).isBlank()) {
                message.put("oaRequestToken", String.valueOf(oaToken));
            }
            try {
                message.put("callbackContext", objectMapper.writeValueAsString(dto.getCallbackContext()));
            } catch (Exception ignored) {
            }
        }
        redisStreamUtil.publishGlobalText(streamKey, message);
    }

    public void recordDeadLetter(Long tenantId, String streamKey, ApprovalResultDTO dto, String dedupKey, String error) {
        long resolvedTenant = tenantId != null ? tenantId : (dto.getTenantId() != null ? dto.getTenantId() : 100000L);
        String key = dedupKey != null && !dedupKey.isBlank() ? dedupKey : ("cb_" + System.currentTimeMillis());
        WfDeadLetter existing = deadLetterMapper.selectByCompositeKey(
                resolvedTenant, "BIZ_CALLBACK", dto.getProcessInstanceId(), key);
        try {
            if (existing != null) {
                existing.setRetryCount((existing.getRetryCount() == null ? 0 : existing.getRetryCount()) + 1);
                existing.setLastError(truncate(error, 2000));
                existing.setStatus("PENDING");
                existing.setUpdateTime(LocalDateTime.now());
                deadLetterMapper.updateById(existing);
            } else {
                WfDeadLetter dlq = new WfDeadLetter();
                dlq.setTenantId(resolvedTenant);
                dlq.setSourceType("BIZ_CALLBACK");
                dlq.setStreamKey(streamKey);
                dlq.setInstanceId(dto.getProcessInstanceId());
                dlq.setBusinessType(dto.getBusinessType());
                dlq.setBusinessId(dto.getBusinessId());
                dlq.setDedupKey(key);
                dlq.setPayloadJson(objectMapper.writeValueAsString(dto));
                dlq.setRetryCount(1);
                dlq.setLastError(truncate(error, 2000));
                dlq.setStatus("PENDING");
                dlq.setCreateTime(LocalDateTime.now());
                dlq.setUpdateTime(LocalDateTime.now());
                deadLetterMapper.insert(dlq);
            }
            raiseCallbackAlert(resolvedTenant, dto, key, error);
        } catch (Exception inner) {
            log.error("[CallbackRelay] 写入死信表失败 instanceId={} err={}", dto.getProcessInstanceId(), inner.getMessage());
        }
    }

    private void raiseCallbackAlert(Long tenantId, ApprovalResultDTO dto, String dedupKey, String error) {
        String alertDedup = "DLQ_CB:" + dto.getProcessInstanceId() + ":" + dedupKey;
        if (alertMapper.selectByDedupKey(tenantId, alertDedup) != null) {
            return;
        }
        WfAlert alert = new WfAlert();
        alert.setTenantId(tenantId);
        alert.setAlertCategory(AlertCategory.ENGINE_ANOMALY.name());
        alert.setAlertCode("CALLBACK_FAILED");
        alert.setSeverity("CRITICAL");
        alert.setInstanceId(dto.getProcessInstanceId());
        alert.setBusinessType(dto.getBusinessType());
        alert.setBusinessId(dto.getBusinessId());
        alert.setSummary("业务终态回调投递失败(" + dto.getBusinessType() + "): " + truncate(error, 240));
        alert.setDedupKey(alertDedup);
        alert.setResolvedFlag(0);
        alert.setAlertTime(LocalDateTime.now());
        try {
            Map<String, Object> diag = new LinkedHashMap<>();
            diag.put("id", "root_cb_fail");
            diag.put("label", "终态业务回调 Stream 投递异常");
            diag.put("severity", "CRITICAL");
            diag.put("detail", truncate(error, 500));
            diag.put("suggestedAction", "请在死信队列检查 Redis 与目标业务服务状态后执行一键重放");
            alert.setDiagnosticJson(objectMapper.writeValueAsString(diag));
        } catch (Exception ignored) {
        }
        alertMapper.insert(alert);
    }

    private void putIfPresent(Map<String, String> map, String key, Object val) {
        if (val != null) {
            map.put(key, String.valueOf(val));
        }
    }

    private String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max);
    }
}
