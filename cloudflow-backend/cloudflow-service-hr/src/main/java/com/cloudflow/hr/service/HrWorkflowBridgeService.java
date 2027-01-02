package com.cloudflow.hr.service;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.event.core.BusinessEventEnvelope;
import com.cloudflow.common.event.outbox.OutboxPublisher;
import com.cloudflow.common.event.workflow.WorkflowFallbackRetryContext;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.hr.client.WorkflowServiceClient;
import com.cloudflow.hr.client.dto.ProcessStartDTO;
import com.cloudflow.hr.domain.dto.HrWorkflowCancelPayload;
import com.cloudflow.hr.domain.dto.HrWorkflowStartPayload;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrWorkflowBindingMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/**
 * HR 统一工作流 Outbox 桥接服务。
 * 所有 HR 业务模块均通过本服务在事务内写入发件箱，由消费者在事务外启动或作废审批流并回写实例号。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HrWorkflowBridgeService {

    public static final String START_EVENT_TYPE = "HR_UNIFIED_WORKFLOW_START";
    public static final String CANCEL_EVENT_TYPE = "HR_UNIFIED_WORKFLOW_CANCEL";
    public static final String RESERVATION_PREFIX = "HR-PENDING:";

    private static final long DEFAULT_TENANT_ID = 100000L;

    private final OutboxPublisher outboxPublisher;
    private final ObjectMapper objectMapper;
    private final WorkflowServiceClient workflowServiceClient;
    private final HrWorkflowBindingMapper workflowBindingMapper;
    private final PlatformTransactionManager transactionManager;

    public String submitApproval(String businessType,
                                 Long businessId,
                                 String businessNo,
                                 String processDefinitionKey,
                                 String processTitle,
                                 Long startUserId,
                                 Map<String, Object> variables) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new HrBusinessException("TX_REQUIRED", "提交审批必须在数据库事务内与单据状态原子保存");
        }
        if (!StringUtils.hasText(businessType) || businessId == null || !StringUtils.hasText(processDefinitionKey)) {
            throw new HrBusinessException("INVALID_WORKFLOW_REQUEST", "工作流提交参数不完整");
        }
        Long tenantId = currentTenantId();
        Long resolvedStartUserId = startUserId != null ? startUserId : UserContext.getUserId();
        if (resolvedStartUserId == null) {
            throw new HrBusinessException("UNAUTHORIZED", "发起审批必须绑定有效系统用户");
        }

        String reservationToken = RESERVATION_PREFIX + UUID.randomUUID();
        HrWorkflowStartPayload payload = new HrWorkflowStartPayload();
        payload.setTenantId(tenantId);
        payload.setBusinessType(businessType);
        payload.setBusinessId(businessId);
        payload.setBusinessNo(businessNo);
        payload.setProcessDefinitionKey(processDefinitionKey);
        payload.setProcessTitle(processTitle);
        payload.setStartUserId(resolvedStartUserId);
        payload.setReservationToken(reservationToken);

        Map<String, Object> mergedVariables = new LinkedHashMap<>();
        if (variables != null) {
            mergedVariables.putAll(variables);
        }
        mergedVariables.put("hrReservationToken", reservationToken);
        payload.setVariables(mergedVariables);

        try {
            outboxPublisher.publish(BusinessEventEnvelope.builder()
                    .eventType(START_EVENT_TYPE)
                    .sourceModule("cloudflow-hr")
                    .sourceId(businessId)
                    .tenantId(tenantId)
                    .occurredAt(LocalDateTime.now())
                    .payload(objectMapper.writeValueAsString(payload))
                    .build());
        } catch (JsonProcessingException ex) {
            throw new HrBusinessException("WORKFLOW_OUTBOX_ERROR", "写入审批启动发件箱失败", ex);
        }
        return reservationToken;
    }

    @Audit(name = "取消HR关联审批", highRisk = true)
    public void cancelApproval(String businessType,
                               Long businessId,
                               String processInstanceId,
                               String reason) {
        if (!StringUtils.hasText(businessType) || businessId == null) {
            return;
        }
        Long tenantId = currentTenantId();
        String effectiveInstanceId = (StringUtils.hasText(processInstanceId) && !isReservationToken(processInstanceId))
                ? processInstanceId
                : null;
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            HrWorkflowCancelPayload payload = new HrWorkflowCancelPayload();
            payload.setTenantId(tenantId);
            payload.setBusinessType(businessType);
            payload.setBusinessId(businessId);
            payload.setProcessInstanceId(effectiveInstanceId);
            payload.setReason(StringUtils.hasText(reason) ? reason : "业务单据已撤回或取消");
            try {
                outboxPublisher.publish(BusinessEventEnvelope.builder()
                        .eventType(CANCEL_EVENT_TYPE)
                        .sourceModule("cloudflow-hr")
                        .sourceId(businessId)
                        .tenantId(tenantId)
                        .occurredAt(LocalDateTime.now())
                        .payload(objectMapper.writeValueAsString(payload))
                        .build());
            } catch (JsonProcessingException ex) {
                throw new HrBusinessException("WORKFLOW_CANCEL_OUTBOX_ERROR", "写入审批作废发件箱失败", ex);
            }
            return;
        }
        workflowServiceClient.cancelProcess(tenantId, effectiveInstanceId, businessType, businessId);
    }

    public String executeStart(HrWorkflowStartPayload payload) {
        if (payload == null || payload.getTenantId() == null || payload.getBusinessId() == null
                || !StringUtils.hasText(payload.getBusinessType())
                || !StringUtils.hasText(payload.getProcessDefinitionKey())) {
            throw new HrBusinessException("INVALID_WORKFLOW_REQUEST", "发件箱审批启动载荷不完整");
        }
        ProcessStartDTO startDTO = new ProcessStartDTO();
        startDTO.setTenantId(payload.getTenantId());
        startDTO.setBusinessType(payload.getBusinessType());
        startDTO.setBusinessId(payload.getBusinessId());
        startDTO.setBusinessNo(payload.getBusinessNo());
        startDTO.setProcessDefinitionKey(payload.getProcessDefinitionKey());
        startDTO.setProcessTitle(payload.getProcessTitle());
        startDTO.setStartUserId(payload.getStartUserId());
        startDTO.setVariables(payload.getVariables());

        AtomicReference<R<String>> resultRef = new AtomicReference<>();
        WorkflowFallbackRetryContext.runRetrying(() -> resultRef.set(workflowServiceClient.startProcess(startDTO)));
        R<String> response = resultRef.get();
        if (response == null || !response.isSuccess() || !StringUtils.hasText(response.getData())) {
            String msg = response == null ? "Workflow 服务无响应" : response.getMsg();
            throw new HrBusinessException("WORKFLOW_START_FAILED",
                    "启动审批流失败 [" + payload.getBusinessType() + "/" + payload.getBusinessId() + "]：" + msg);
        }
        String instanceId = response.getData();
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        tx.executeWithoutResult(status -> {
            int bound = bindInstance(payload.getTenantId(), payload.getBusinessType(),
                    payload.getBusinessId(), payload.getReservationToken(), instanceId);
            if (bound <= 0) {
                log.info("HR工作流实例回写未命中占位符（可能已绑定或单据已撤回）: type={}, id={}, instanceId={}",
                        payload.getBusinessType(), payload.getBusinessId(), instanceId);
            }
        });
        return instanceId;
    }

    @Audit(name = "执行HR审批取消", highRisk = true)
    public void executeCancel(HrWorkflowCancelPayload payload) {
        if (payload == null || payload.getTenantId() == null || payload.getBusinessId() == null
                || !StringUtils.hasText(payload.getBusinessType())) {
            return;
        }
        R<Void> response = workflowServiceClient.cancelProcess(
                payload.getTenantId(),
                payload.getProcessInstanceId(),
                payload.getBusinessType(),
                payload.getBusinessId());
        if (response == null || !response.isSuccess()) {
            String msg = response == null ? "Workflow 服务无响应" : response.getMsg();
            throw new HrBusinessException("WORKFLOW_CANCEL_FAILED",
                    "作废审批流失败 [" + payload.getBusinessType() + "/" + payload.getBusinessId() + "]：" + msg);
        }
    }

    public int bindInstance(Long tenantId,
                            String businessType,
                            Long businessId,
                            String expectedToken,
                            String instanceId) {
        LocalDateTime now = LocalDateTime.now();
        String token = expectedToken == null ? "" : expectedToken;
        return switch (businessType) {
            case "HR_LIFECYCLE" -> workflowBindingMapper.bindLifecycleInstance(tenantId, businessId, token, instanceId, now);
            case "HR_RECRUITMENT" -> workflowBindingMapper.bindRecruitmentInstance(tenantId, businessId, token, instanceId, now);
            case "OFFER" -> workflowBindingMapper.bindOfferInstance(tenantId, businessId, token, instanceId, now);
            case "HR_TIME_REQUEST" -> workflowBindingMapper.bindTimeRequestInstance(tenantId, businessId, token, instanceId, now);
            case "HR_COMP_CHANGE" -> workflowBindingMapper.bindCompChangeInstance(tenantId, businessId, token, instanceId, now);
            case "HR_PERFORMANCE_PLAN" -> workflowBindingMapper.bindPerformancePlanInstance(tenantId, businessId, token, instanceId, now);
            case "HR_PERFORMANCE_RESULT" -> workflowBindingMapper.bindPerformanceResultInstance(tenantId, businessId, token, instanceId, now);
            case "HR_CERTIFICATE_REQUEST" -> workflowBindingMapper.bindCertificateInstance(tenantId, businessId, token, instanceId, now);
            case "HR_CONTRACT_SIGN" -> workflowBindingMapper.bindContractSignInstance(tenantId, businessId, token, instanceId, now);
            case "HR_TRAINING_ENROLLMENT" -> workflowBindingMapper.bindTrainingEnrollmentInstance(tenantId, businessId, token, instanceId, now);
            case "HR_TALENT_REVIEW" -> workflowBindingMapper.bindTalentReviewInstance(tenantId, businessId, token, instanceId, now);
            case "HR_TALENT_SUCCESSION" -> workflowBindingMapper.bindTalentSuccessionInstance(tenantId, businessId, token, instanceId, now);
            case "HR_BENEFIT_REQUEST" -> workflowBindingMapper.bindBenefitRequestInstance(tenantId, businessId, token, instanceId, now);
            case "HR_MALL_ORDER" -> workflowBindingMapper.bindMallOrderInstance(tenantId, businessId, token, instanceId, now);
            case "HR_WORK_INJURY" -> workflowBindingMapper.bindWorkInjuryInstance(tenantId, businessId, token, instanceId, now);
            case "HR_LABOR_DISPUTE" -> workflowBindingMapper.bindLaborDisputeInstance(tenantId, businessId, token, instanceId, now);
            case "HR_ATTENDANCE_APPEAL" -> workflowBindingMapper.bindAttendanceAppealInstance(tenantId, businessId, token, instanceId, now);
            case "HR_PAYROLL_CORRECTION" -> workflowBindingMapper.bindPayrollCorrectionInstance(tenantId, businessId, token, instanceId, now);
            case "HR_PAYROLL_BATCH" -> workflowBindingMapper.bindPayrollBatchInstance(tenantId, businessId, token, instanceId, now);
            default -> throw new HrBusinessException("UNSUPPORTED_BUSINESS_TYPE", "不支持的工作流绑定类型：" + businessType);
        };
    }

    public boolean updateStatusByCallback(Long tenantId,
                                          String businessType,
                                          Long businessId,
                                          String instanceId,
                                          Collection<String> allowedStatuses,
                                          String targetStatus,
                                          String updateBy) {
        LocalDateTime now = LocalDateTime.now();
        int updated = switch (businessType) {
            case "HR_LIFECYCLE" -> workflowBindingMapper.updateLifecycleStatusByCallback(tenantId, businessId, instanceId, allowedStatuses, targetStatus, updateBy, now);
            case "HR_RECRUITMENT" -> workflowBindingMapper.updateRecruitmentStatusByCallback(tenantId, businessId, instanceId, allowedStatuses, targetStatus, updateBy, now);
            case "OFFER" -> workflowBindingMapper.updateOfferStatusByCallback(tenantId, businessId, instanceId, allowedStatuses, targetStatus, updateBy, now);
            case "HR_TIME_REQUEST" -> workflowBindingMapper.updateTimeRequestStatusByCallback(tenantId, businessId, instanceId, allowedStatuses, targetStatus, updateBy, now);
            case "HR_COMP_CHANGE" -> workflowBindingMapper.updateCompChangeStatusByCallback(tenantId, businessId, instanceId, allowedStatuses, targetStatus, updateBy, now);
            case "HR_PERFORMANCE_PLAN" -> workflowBindingMapper.updatePerformancePlanStatusByCallback(tenantId, businessId, instanceId, allowedStatuses, targetStatus, updateBy, now);
            case "HR_PERFORMANCE_RESULT" -> workflowBindingMapper.updatePerformanceResultStatusByCallback(tenantId, businessId, instanceId, allowedStatuses, targetStatus, updateBy, now);
            case "HR_CERTIFICATE_REQUEST" -> workflowBindingMapper.updateCertificateStatusByCallback(tenantId, businessId, instanceId, allowedStatuses, targetStatus, updateBy, now);
            case "HR_CONTRACT_SIGN" -> workflowBindingMapper.updateContractSignStatusByCallback(tenantId, businessId, instanceId, allowedStatuses, targetStatus, updateBy, now);
            case "HR_TRAINING_ENROLLMENT" -> workflowBindingMapper.updateTrainingEnrollmentStatusByCallback(tenantId, businessId, instanceId, allowedStatuses, targetStatus, updateBy, now);
            case "HR_TALENT_REVIEW" -> workflowBindingMapper.updateTalentReviewStatusByCallback(tenantId, businessId, instanceId, allowedStatuses, targetStatus, updateBy, now);
            case "HR_TALENT_SUCCESSION" -> workflowBindingMapper.updateTalentSuccessionStatusByCallback(tenantId, businessId, instanceId, allowedStatuses, targetStatus, updateBy, now);
            case "HR_BENEFIT_REQUEST" -> workflowBindingMapper.updateBenefitRequestStatusByCallback(tenantId, businessId, instanceId, allowedStatuses, targetStatus, updateBy, now);
            case "HR_MALL_ORDER" -> workflowBindingMapper.updateMallOrderStatusByCallback(tenantId, businessId, instanceId, allowedStatuses, targetStatus, updateBy, now);
            case "HR_WORK_INJURY" -> workflowBindingMapper.updateWorkInjuryStatusByCallback(tenantId, businessId, instanceId, allowedStatuses, targetStatus, updateBy, now);
            case "HR_LABOR_DISPUTE" -> workflowBindingMapper.updateLaborDisputeStatusByCallback(tenantId, businessId, instanceId, allowedStatuses, targetStatus, updateBy, now);
            case "HR_ATTENDANCE_APPEAL" -> workflowBindingMapper.updateAttendanceAppealStatusByCallback(tenantId, businessId, instanceId, allowedStatuses, targetStatus, updateBy, now);
            case "HR_PAYROLL_CORRECTION" -> workflowBindingMapper.updatePayrollCorrectionStatusByCallback(tenantId, businessId, instanceId, allowedStatuses, targetStatus, updateBy, now);
            case "HR_PAYROLL_BATCH" -> workflowBindingMapper.updatePayrollBatchStatusByCallback(tenantId, businessId, instanceId, allowedStatuses, targetStatus, updateBy, now);
            default -> throw new HrBusinessException("UNSUPPORTED_BUSINESS_TYPE", "不支持的工作流回调类型：" + businessType);
        };
        return updated > 0;
    }

    public static boolean isReservationToken(String value) {
        return value != null && value.startsWith(RESERVATION_PREFIX);
    }

    private Long currentTenantId() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            tenantId = UserContext.getTenantId();
        }
        return tenantId != null ? tenantId : DEFAULT_TENANT_ID;
    }
}
