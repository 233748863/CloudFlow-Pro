package com.cloudflow.workflow.service.callback;

import com.cloudflow.common.event.core.BusinessEventEnvelope;
import com.cloudflow.common.event.outbox.OutboxPublisher;
import com.cloudflow.common.workflow.callback.domain.ApprovalResultDTO;
import com.cloudflow.common.workflow.callback.registry.BusinessTypeDef;
import com.cloudflow.common.workflow.callback.registry.BusinessTypeRegistry;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.domain.enums.InstanceStatus;
import com.cloudflow.workflow.mapper.WfInstanceLinkMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 统一事务性 Outbox 终态回调发布器：确保 7 类终态与业务回调事件在同一本地数据库事务中原子落库，
 * 并在负向终结时自动释放关联单据独占锁。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OutboxLifecyclePublisher {

    public static final String EVENT_TYPE_APPROVAL_CALLBACK = "WORKFLOW_APPROVAL_CALLBACK";

    private final OutboxPublisher outboxPublisher;
    private final BusinessTypeRegistry businessTypeRegistry;
    private final WfInstanceLinkMapper instanceLinkMapper;
    private final ObjectMapper objectMapper;

    /**
     * 在当前数据库事务内发布终态回调事件。
     */
    public void publishTerminalInTx(WfInstance instance, InstanceStatus terminalStatus,
                                    Long operatorId, String operatorName, String comment, String terminalReason) {
        if (instance == null || terminalStatus == null || !terminalStatus.isTerminal()) {
            return;
        }
        // 非审批通过终态自动释放关联单据独占锁（如出差单被报销单撤回/驳回后可重新关联）
        if (terminalStatus.isClosedWithoutApproval()) {
            instanceLinkMapper.releaseBySourceInstance(instance.getTenantId(), instance.getInstanceId());
        }

        String callbackResult = terminalStatus.toCallbackResult();
        if (callbackResult == null) {
            return;
        }
        String streamKey = resolveStreamKey(instance);
        if (streamKey == null || streamKey.isBlank()) {
            return;
        }

        Map<String, Object> bizVars = readMap(instance.getBusinessVarsJson());
        String businessType = resolveBusinessType(instance, bizVars);
        Long businessId = resolveBusinessId(instance, bizVars);
        if (businessType == null || businessId == null) {
            return;
        }

        String eventId = "wfcb_" + instance.getInstanceId() + "_" + terminalStatus.name()
                + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        ApprovalResultDTO dto = new ApprovalResultDTO();
        dto.setEventId(eventId);
        dto.setTenantId(instance.getTenantId());
        dto.setProcessInstanceId(instance.getInstanceId());
        dto.setBusinessType(businessType);
        dto.setBusinessId(businessId);
        dto.setBusinessNo(instance.getBusinessNo() != null ? instance.getBusinessNo() : instance.getProcessNo());
        dto.setApprovalResult(callbackResult);
        dto.setApproverId(operatorId);
        dto.setApproverName(operatorName);
        dto.setApprovalComment(comment);
        dto.setTerminalReason(terminalReason != null ? terminalReason : comment);
        dto.setVariables(bizVars);
        dto.setCallbackContext(bizVars);
        dto.setApprovalTime(System.currentTimeMillis());

        Map<String, Object> relayPayload = new LinkedHashMap<>();
        relayPayload.put("streamKey", streamKey);
        relayPayload.put("callback", dto);

        try {
            BusinessEventEnvelope envelope = BusinessEventEnvelope.builder()
                    .eventId(eventId)
                    .eventType(EVENT_TYPE_APPROVAL_CALLBACK)
                    .sourceModule("cloudflow-workflow")
                    .sourceId(businessId)
                    .tenantId(instance.getTenantId())
                    .payload(objectMapper.writeValueAsString(relayPayload))
                    .build();
            outboxPublisher.publishOnceAt(envelope, null);
            log.info("[OutboxCallback] 终态回调已同事务入箱 instanceId={} status={} stream={} bizType={} bizId={}",
                    instance.getInstanceId(), terminalStatus, streamKey, businessType, businessId);
        } catch (Exception ex) {
            throw new IllegalStateException("写入终态业务回调 Outbox 失败: " + ex.getMessage(), ex);
        }
    }

    private String resolveStreamKey(WfInstance instance) {
        if (instance.getCallbackStreamKey() != null && !instance.getCallbackStreamKey().isBlank()) {
            return instance.getCallbackStreamKey();
        }
        Map<String, Object> vars = readMap(instance.getBusinessVarsJson());
        Object fromVar = vars.get("callbackStreamKey");
        if (fromVar != null && !String.valueOf(fromVar).isBlank()) {
            return String.valueOf(fromVar);
        }
        String bizType = resolveBusinessType(instance, vars);
        if (bizType != null) {
            BusinessTypeDef def = businessTypeRegistry.find(bizType).orElse(null);
            if (def != null && def.getCallbackStreamKey() != null && !def.getCallbackStreamKey().isBlank()) {
                return def.getCallbackStreamKey();
            }
        }
        return null;
    }

    private String resolveBusinessType(WfInstance instance, Map<String, Object> vars) {
        if (instance.getBusinessType() != null && !instance.getBusinessType().isBlank()) {
            return instance.getBusinessType();
        }
        Object fromVar = vars.get("businessType");
        if (fromVar != null && !String.valueOf(fromVar).isBlank()) {
            return String.valueOf(fromVar);
        }
        if (instance.getBusinessKey() != null && instance.getBusinessKey().contains(":")) {
            return instance.getBusinessKey().split(":")[0];
        }
        return null;
    }

    private Long resolveBusinessId(WfInstance instance, Map<String, Object> vars) {
        if (instance.getBusinessId() != null) {
            return instance.getBusinessId();
        }
        Object fromVar = vars.get("businessId");
        if (fromVar instanceof Number num) {
            return num.longValue();
        }
        if (fromVar != null) {
            try {
                return Long.parseLong(String.valueOf(fromVar));
            } catch (NumberFormatException ignored) {
            }
        }
        if (instance.getBusinessKey() != null && instance.getBusinessKey().contains(":")) {
            String[] parts = instance.getBusinessKey().split(":");
            if (parts.length >= 2) {
                try {
                    return Long.parseLong(parts[1]);
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return null;
    }

    private Map<String, Object> readMap(String json) {
        if (json == null || json.isBlank()) {
            return new LinkedHashMap<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception ignored) {
            return new LinkedHashMap<>();
        }
    }
}
