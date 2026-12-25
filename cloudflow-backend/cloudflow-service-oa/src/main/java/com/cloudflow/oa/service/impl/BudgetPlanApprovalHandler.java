package com.cloudflow.oa.service.impl;

import com.cloudflow.common.workflow.callback.config.WorkflowCallbackConstants;
import com.cloudflow.common.workflow.callback.domain.ApprovalResultDTO;
import com.cloudflow.common.workflow.callback.util.WorkflowCallbackInstanceGuard;
import com.cloudflow.oa.constant.OaBusinessTypes;
import com.cloudflow.oa.domain.OaBudgetPlan;
import com.cloudflow.oa.domain.dto.OaApprovalRequest;
import com.cloudflow.oa.mapper.OaBudgetPlanMapper;
import com.cloudflow.oa.service.OaApprovalParticipant;
import com.cloudflow.oa.service.OaWorkflowBridgeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class BudgetPlanApprovalHandler implements OaApprovalParticipant {

    private final OaBudgetPlanMapper budgetPlanMapper;
    private final OaWorkflowBridgeService oaWorkflowBridgeService;

    @Override
    public String getSupportedBusinessType() {
        return OaBusinessTypes.BUDGET_PLAN;
    }

    @Override
    public String currentInstance(Long businessId) {
        OaBudgetPlan plan = budgetPlanMapper.selectById(businessId);
        return plan == null ? null : plan.getInstanceId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void bindInstance(OaApprovalRequest request, String instanceId) {
        int updated = budgetPlanMapper.bindInstance(
                request.getBusinessId(),
                request.getReservation(),
                instanceId,
                LocalDateTime.now());
        if (updated > 0) {
            oaWorkflowBridgeService.recordBinding(request, instanceId);
        }
    }

    @Override
    public void handleApproved(ApprovalResultDTO dto) {
        updateStatus(dto, "APPROVED");
    }

    @Override
    public void handleRejected(ApprovalResultDTO dto) {
        updateStatus(dto, "REJECTED");
    }

    private void updateStatus(ApprovalResultDTO dto, String status) {
        int updated = budgetPlanMapper.updateStatusByInstance(
                dto.getBusinessId(),
                dto.getProcessInstanceId(),
                status,
                WorkflowCallbackConstants.WORKFLOW_UPDATE_BY,
                LocalDateTime.now());
        if (updated <= 0) {
            OaBudgetPlan plan = budgetPlanMapper.selectById(dto.getBusinessId());
            if (plan == null) {
                throw new IllegalStateException("未找到预算主表记录，businessId=" + dto.getBusinessId());
            }
            if (OaWorkflowBridgeServiceImpl.isReservationToken(plan.getInstanceId())) {
                oaWorkflowBridgeService.matches(plan.getInstanceId(), dto);
            }
            if (WorkflowCallbackInstanceGuard.shouldSkipStaleCallback(
                    "预算主表", dto.getBusinessId(), plan.getInstanceId(), dto.getProcessInstanceId())) {
                return;
            }
            throw new IllegalStateException("预算主表审批结果回写失败，businessId=" + dto.getBusinessId());
        }
        log.info("预算主表审批结果已回写: businessId={}, status={}", dto.getBusinessId(), status);
    }
}
