package com.cloudflow.oa.service.impl;

import com.cloudflow.common.workflow.callback.config.WorkflowCallbackConstants;
import com.cloudflow.common.workflow.callback.domain.ApprovalResultDTO;
import com.cloudflow.common.workflow.callback.util.WorkflowCallbackInstanceGuard;
import com.cloudflow.oa.constant.OaBusinessTypes;
import com.cloudflow.oa.domain.BizExpenseClaim;
import com.cloudflow.oa.domain.BizExpenseItem;
import com.cloudflow.oa.domain.dto.OaApprovalRequest;
import com.cloudflow.oa.mapper.BizExpenseClaimMapper;
import com.cloudflow.oa.mapper.BizExpenseItemMapper;
import com.cloudflow.oa.service.IOaBudgetService;
import com.cloudflow.oa.service.OaApprovalParticipant;
import com.cloudflow.oa.service.OaWorkflowBridgeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 报销申请统一工作流参与者与审批结果处理器。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExpenseClaimApprovalHandler implements OaApprovalParticipant {

    private final BizExpenseClaimMapper expenseClaimMapper;
    private final BizExpenseItemMapper expenseItemMapper;
    private final IOaBudgetService oaBudgetService;
    private final OaWorkflowBridgeService oaWorkflowBridgeService;

    @Override
    public String getSupportedBusinessType() {
        return OaBusinessTypes.EXPENSE_CLAIM;
    }

    @Override
    public String currentInstance(Long businessId) {
        BizExpenseClaim claim = expenseClaimMapper.selectById(businessId);
        return claim == null ? null : claim.getInstanceId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void bindInstance(OaApprovalRequest request, String instanceId) {
        int updated = expenseClaimMapper.bindInstance(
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
    @Transactional(rollbackFor = Exception.class)
    public void handleRejected(ApprovalResultDTO dto) {
        if (updateStatus(dto, "REJECTED")) {
            releaseBudget(dto.getBusinessId());
        }
    }

    private boolean updateStatus(ApprovalResultDTO dto, String status) {
        int updated = expenseClaimMapper.updateStatusByInstance(
                dto.getBusinessId(),
                dto.getProcessInstanceId(),
                status,
                WorkflowCallbackConstants.WORKFLOW_UPDATE_BY,
                LocalDateTime.now());
        if (updated <= 0) {
            BizExpenseClaim claim = expenseClaimMapper.selectById(dto.getBusinessId());
            if (claim == null) {
                throw new IllegalStateException("未找到报销申请记录，businessId=" + dto.getBusinessId());
            }
            if (OaWorkflowBridgeServiceImpl.isReservationToken(claim.getInstanceId())) {
                oaWorkflowBridgeService.matches(claim.getInstanceId(), dto);
            }
            if (WorkflowCallbackInstanceGuard.shouldSkipStaleCallback(
                    "报销申请", dto.getBusinessId(), claim.getInstanceId(), dto.getProcessInstanceId())) {
                return false;
            }
            throw new IllegalStateException("报销申请审批结果回写失败，businessId=" + dto.getBusinessId());
        }
        log.info("报销申请审批结果已回写: businessId={}, status={}, instanceId={}",
                dto.getBusinessId(), status, dto.getProcessInstanceId());
        return true;
    }

    private void releaseBudget(Long claimId) {
        BizExpenseClaim claim = expenseClaimMapper.selectById(claimId);
        if (claim == null) {
            return;
        }
        List<BizExpenseItem> items = expenseItemMapper.selectByClaimId(claimId);
        if (items == null || items.isEmpty()) {
            oaBudgetService.releaseBudget(
                    OaBusinessTypes.EXPENSE_CLAIM,
                    claim.getId(),
                    claim.getClaimNo(),
                    claim.getDeptId(),
                    claim.getDeptName(),
                    claim.getProjectId(),
                    claim.getProjectName(),
                    claim.getBudgetSubjectCode(),
                    claim.getBudgetSubjectName(),
                    claim.getTotalAmount(),
                    "报销驳回释放预算"
            );
            return;
        }
        items.forEach(item -> oaBudgetService.releaseBudget(
                OaBusinessTypes.EXPENSE_CLAIM,
                claim.getId(),
                claim.getClaimNo(),
                claim.getDeptId(),
                claim.getDeptName(),
                claim.getProjectId(),
                claim.getProjectName(),
                item.getBudgetSubjectCode() != null && !item.getBudgetSubjectCode().isBlank() ? item.getBudgetSubjectCode() : claim.getBudgetSubjectCode(),
                item.getBudgetSubjectName() != null && !item.getBudgetSubjectName().isBlank() ? item.getBudgetSubjectName() : claim.getBudgetSubjectName(),
                item.getAmount(),
                "报销明细驳回释放预算"
        ));
    }
}
