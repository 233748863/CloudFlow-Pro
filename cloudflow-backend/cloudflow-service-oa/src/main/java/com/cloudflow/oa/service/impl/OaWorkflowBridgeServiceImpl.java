package com.cloudflow.oa.service.impl;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.event.core.BusinessEventEnvelope;
import com.cloudflow.common.event.outbox.OutboxPublisher;
import com.cloudflow.common.workflow.callback.config.WorkflowCallbackConstants;
import com.cloudflow.common.workflow.callback.domain.ApprovalResultDTO;
import com.cloudflow.oa.domain.OaTraceEvent;
import com.cloudflow.oa.domain.dto.BusinessProcessInvalidateDTO;
import com.cloudflow.oa.domain.dto.OaApprovalRequest;
import com.cloudflow.oa.domain.dto.OaWorkflowCancelRequest;
import com.cloudflow.oa.mapper.OaTraceEventMapper;
import com.cloudflow.oa.service.IOaTraceEventService;
import com.cloudflow.oa.service.OaWorkflowBridgeService;
import com.cloudflow.oa.service.remote.RemoteWorkflowService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * OA 模块唯一工作流桥接实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OaWorkflowBridgeServiceImpl implements OaWorkflowBridgeService {

    private final OutboxPublisher outboxPublisher;
    private final ObjectMapper objectMapper;
    private final IOaTraceEventService traceEventService;
    private final OaTraceEventMapper traceEventMapper;
    private final RemoteWorkflowService remoteWorkflowService;

    @Override
    public String submitApproval(String businessType,
                                 Long businessId,
                                 String businessNo,
                                 String processDefKey,
                                 Map<String, Object> variables) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("提交审批必须在数据库事务内与单据状态原子保存");
        }
        Long tenantId = OaRecordSupport.tenantId();
        Long startUserId = OaRecordSupport.require(UserContext.getUserId(), "提交人不能为空");
        String startUserName = OaRecordSupport.userName();

        OaApprovalRequest request = new OaApprovalRequest();
        request.setTenantId(tenantId);
        request.setBusinessType(businessType);
        request.setBusinessId(businessId);
        request.setBusinessNo(businessNo);
        request.setProcessKey(processDefKey);
        request.setStartUserId(startUserId);
        request.setStartUserName(startUserName);
        request.setReservation(RESERVATION_PREFIX + UUID.randomUUID());

        Map<String, Object> mergedVariables = new HashMap<>();
        if (variables != null) {
            mergedVariables.putAll(variables);
        }
        mergedVariables.put("oaRequestToken", request.getReservation());
        WorkflowCallbackConstants.applyCallbackMetadata(
                mergedVariables,
                businessType,
                businessId,
                businessNo,
                CALLBACK_STREAM_KEY);
        request.setVariables(mergedVariables);

        try {
            outboxPublisher.publish(BusinessEventEnvelope.builder()
                    .eventType(START_EVENT_TYPE)
                    .sourceModule("cloudflow-oa")
                    .sourceId(businessId)
                    .tenantId(tenantId)
                    .payload(objectMapper.writeValueAsString(request))
                    .build());
        } catch (Exception ex) {
            throw new IllegalStateException("写入审批发件箱失败，已回滚单据提交: " + businessType + "/" + businessId, ex);
        }
        return request.getReservation();
    }

    @Override
    @Audit(name = "取消OA关联审批流程", highRisk = true)
    public void cancelWorkflow(String businessType,
                               Long businessId,
                               String instanceId,
                               String reason) {
        cancelWorkflowForTenant(OaRecordSupport.tenantId(), businessType, businessId, instanceId, reason);
    }

    @Override
    @Audit(name = "按租户取消OA关联审批流程", highRisk = true)
    public void cancelWorkflowForTenant(Long tenantId,
                                        String businessType,
                                        Long businessId,
                                        String instanceId,
                                        String reason) {
        if (tenantId == null || !StringUtils.hasText(businessType) || businessId == null) {
            return;
        }
        String effectiveInstanceId = (StringUtils.hasText(instanceId) && !isReservationToken(instanceId))
                ? instanceId
                : null;
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            OaWorkflowCancelRequest payload = new OaWorkflowCancelRequest();
            payload.setTenantId(tenantId);
            payload.setBusinessType(businessType);
            payload.setBusinessId(businessId);
            payload.setInstanceId(effectiveInstanceId);
            payload.setReason(StringUtils.hasText(reason) ? reason : "业务单据已撤回或作废");
            try {
                outboxPublisher.publish(BusinessEventEnvelope.builder()
                        .eventType(CANCEL_EVENT_TYPE)
                        .sourceModule("cloudflow-oa")
                        .sourceId(businessId)
                        .tenantId(tenantId)
                        .payload(objectMapper.writeValueAsString(payload))
                        .build());
            } catch (Exception ex) {
                throw new IllegalStateException("写入工作流作废发件箱失败: " + businessType + "/" + businessId, ex);
            }
            return;
        }
        BusinessProcessInvalidateDTO dto = new BusinessProcessInvalidateDTO();
        dto.setTenantId(tenantId);
        dto.setProcessInstanceId(effectiveInstanceId);
        dto.setBusinessType(businessType);
        dto.setBusinessId(businessId);
        dto.setReason(StringUtils.hasText(reason) ? reason : "业务单据已撤回或作废");
        remoteWorkflowService.invalidateByBusiness(dto);
    }

    @Override
    public void recordBinding(OaApprovalRequest request, String instanceId) {
        OaRecordSupport.same(OaRecordSupport.tenantId(), request.getTenantId(), "审批租户不一致");
        try {
            traceEventService.record(
                    request.getTenantId(),
                    request.getBusinessType(),
                    request.getBusinessId(),
                    "WORKFLOW",
                    null,
                    "APPROVAL_BOUND",
                    "审批提交快照",
                    instanceId,
                    request.getStartUserId(),
                    request.getStartUserName(),
                    objectMapper.writeValueAsString(request));
        } catch (Exception ex) {
            throw new IllegalStateException("审批绑定快照保存失败", ex);
        }
    }

    @Override
    public OaApprovalRequest snapshot(ApprovalResultDTO result) {
        List<OaTraceEvent> rows = traceEventMapper.selectBoundApprovalSnapshots(
                OaRecordSupport.tenantId(),
                result.getBusinessType(),
                result.getBusinessId(),
                result.getProcessInstanceId());
        if (rows.size() != 1) {
            throw new IllegalStateException("审批提交快照尚未就绪或存在冲突");
        }
        try {
            return objectMapper.readValue(rows.get(0).getSnapshotJson(), OaApprovalRequest.class);
        } catch (Exception ex) {
            throw new IllegalStateException("审批提交快照解析失败", ex);
        }
    }

    @Override
    public boolean matches(String currentInstanceId, ApprovalResultDTO result) {
        OaRecordSupport.same(OaRecordSupport.tenantId(), result.getTenantId(), "审批租户不一致");
        OaRecordSupport.text(result.getProcessInstanceId(), 64, "审批实例");
        if (isReservationToken(currentInstanceId)
                && result.getVariables() != null
                && Objects.equals(currentInstanceId, result.getVariables().get("oaRequestToken"))) {
            throw new IllegalStateException("审批实例正在绑定，请重试回调");
        }
        return Objects.equals(currentInstanceId, result.getProcessInstanceId());
    }

    public static boolean isReservationToken(String value) {
        return value != null && (value.startsWith(RESERVATION_PREFIX) || value.startsWith("F:"));
    }
}
