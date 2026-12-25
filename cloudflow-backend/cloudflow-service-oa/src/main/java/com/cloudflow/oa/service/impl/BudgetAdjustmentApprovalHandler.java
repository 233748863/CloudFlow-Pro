package com.cloudflow.oa.service.impl;

import com.cloudflow.common.workflow.callback.config.WorkflowCallbackConstants;
import com.cloudflow.common.workflow.callback.domain.ApprovalResultDTO;
import com.cloudflow.common.workflow.callback.util.WorkflowCallbackInstanceGuard;
import com.cloudflow.oa.constant.OaBusinessTypes;
import com.cloudflow.oa.domain.OaBudgetAdjustment;
import com.cloudflow.oa.domain.OaBudgetLedger;
import com.cloudflow.oa.domain.OaBudgetLine;
import com.cloudflow.oa.domain.dto.OaApprovalRequest;
import com.cloudflow.oa.mapper.OaBudgetAdjustmentMapper;
import com.cloudflow.oa.mapper.OaBudgetLedgerMapper;
import com.cloudflow.oa.mapper.OaBudgetLineMapper;
import com.cloudflow.oa.mapper.OaBudgetPlanMapper;
import com.cloudflow.oa.service.OaApprovalParticipant;
import com.cloudflow.oa.service.OaWorkflowBridgeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class BudgetAdjustmentApprovalHandler implements OaApprovalParticipant {

    private final OaBudgetAdjustmentMapper budgetAdjustmentMapper;
    private final OaBudgetPlanMapper budgetPlanMapper;
    private final OaBudgetLineMapper budgetLineMapper;
    private final OaBudgetLedgerMapper budgetLedgerMapper;
    private final OaWorkflowBridgeService oaWorkflowBridgeService;

    @Override
    public String getSupportedBusinessType() {
        return OaBusinessTypes.BUDGET_ADJUSTMENT;
    }

    @Override
    public String currentInstance(Long businessId) {
        OaBudgetAdjustment adjustment = budgetAdjustmentMapper.selectById(businessId);
        return adjustment == null ? null : adjustment.getInstanceId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void bindInstance(OaApprovalRequest request, String instanceId) {
        int updated = budgetAdjustmentMapper.bindInstance(
                request.getBusinessId(),
                request.getReservation(),
                instanceId,
                LocalDateTime.now());
        if (updated > 0) {
            oaWorkflowBridgeService.recordBinding(request, instanceId);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleApproved(ApprovalResultDTO dto) {
        if (updateStatus(dto, "APPROVED")) {
            applyAdjustment(dto.getBusinessId());
        }
    }

    @Override
    public void handleRejected(ApprovalResultDTO dto) {
        updateStatus(dto, "REJECTED");
    }

    private boolean updateStatus(ApprovalResultDTO dto, String status) {
        int updated = budgetAdjustmentMapper.updateStatusByInstance(
                dto.getBusinessId(),
                dto.getProcessInstanceId(),
                status,
                WorkflowCallbackConstants.WORKFLOW_UPDATE_BY,
                LocalDateTime.now());
        if (updated <= 0) {
            OaBudgetAdjustment adjustment = budgetAdjustmentMapper.selectById(dto.getBusinessId());
            if (adjustment == null) {
                throw new IllegalStateException("未找到预算调整记录，businessId=" + dto.getBusinessId());
            }
            if (OaWorkflowBridgeServiceImpl.isReservationToken(adjustment.getInstanceId())) {
                oaWorkflowBridgeService.matches(adjustment.getInstanceId(), dto);
            }
            if (WorkflowCallbackInstanceGuard.shouldSkipStaleCallback(
                    "预算调整", dto.getBusinessId(), adjustment.getInstanceId(), dto.getProcessInstanceId())) {
                return false;
            }
            throw new IllegalStateException("预算调整审批结果回写失败，businessId=" + dto.getBusinessId());
        }
        log.info("预算调整审批结果已回写: businessId={}, status={}", dto.getBusinessId(), status);
        return true;
    }

    private void applyAdjustment(Long adjustmentId) {
        OaBudgetAdjustment adjustment = budgetAdjustmentMapper.selectById(adjustmentId);
        if (adjustment == null || adjustment.getBudgetId() == null || adjustment.getChangeAmount() == null) {
            return;
        }
        if (hasAdjustmentLedger(adjustment)) {
            log.info("预算调整已应用，跳过重复回调: adjustmentId={}", adjustmentId);
            return;
        }
        OaBudgetLine line = budgetLineMapper.selectByBudgetIdAndSubjectCode(
                adjustment.getBudgetId(), adjustment.getSubjectCode());
        if (line == null) {
            return;
        }
        if (budgetLineMapper.adjustAmount(line.getLineId(), adjustment.getChangeAmount()) <= 0) {
            throw new IllegalStateException("预算调整应用失败，adjustmentId=" + adjustmentId);
        }
        OaBudgetLine latest = budgetLineMapper.selectById(line.getLineId());
        OaBudgetLedger ledger = new OaBudgetLedger();
        ledger.setTenantId(adjustment.getTenantId());
        ledger.setBudgetId(adjustment.getBudgetId());
        ledger.setLineId(line.getLineId());
        ledger.setTargetType("BUDGET");
        ledger.setTargetId(adjustment.getBudgetId());
        ledger.setBusinessType(OaBusinessTypes.BUDGET_ADJUSTMENT);
        ledger.setBusinessId(adjustment.getAdjustmentId());
        ledger.setBusinessNo(adjustment.getAdjustmentNo());
        ledger.setSubjectCode(adjustment.getSubjectCode());
        ledger.setSubjectName(adjustment.getSubjectName());
        ledger.setOperationType("ADJUST");
        ledger.setAmount(adjustment.getChangeAmount());
        ledger.setAvailableAfter(latest == null ? BigDecimal.ZERO : latest.getAvailableAmount());
        ledger.setStatus("VALID");
        ledger.setRemark(adjustment.getReason());
        ledger.setCreateBy(WorkflowCallbackConstants.WORKFLOW_UPDATE_BY);
        ledger.setCreateTime(LocalDateTime.now());
        budgetLedgerMapper.insert(ledger);

        refreshPlanComputedAmounts(adjustment.getBudgetId());
    }

    private void refreshPlanComputedAmounts(Long budgetId) {
        List<OaBudgetLine> lines = budgetLineMapper.selectByBudgetId(budgetId);
        BigDecimal totalAmount = lines.stream().map(OaBudgetLine::getAmount).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal reservedAmount = lines.stream().map(OaBudgetLine::getReservedAmount).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal actualAmount = lines.stream().map(OaBudgetLine::getActualAmount).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal availableAmount = totalAmount.subtract(reservedAmount).subtract(actualAmount);
        budgetPlanMapper.updateComputedAmounts(
                budgetId,
                totalAmount,
                reservedAmount,
                actualAmount,
                availableAmount,
                WorkflowCallbackConstants.WORKFLOW_UPDATE_BY,
                LocalDateTime.now());
    }

    private boolean hasAdjustmentLedger(OaBudgetAdjustment adjustment) {
        long count = budgetLedgerMapper.countByBusinessOperation(
                adjustment.getTenantId(),
                OaBusinessTypes.BUDGET_ADJUSTMENT,
                adjustment.getAdjustmentId(),
                "ADJUST");
        return count > 0L;
    }
}
