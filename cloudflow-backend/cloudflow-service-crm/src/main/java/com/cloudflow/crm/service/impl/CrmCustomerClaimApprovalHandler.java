package com.cloudflow.crm.service.impl;

import com.cloudflow.common.workflow.callback.config.WorkflowCallbackConstants;
import com.cloudflow.common.workflow.callback.domain.ApprovalResultDTO;
import com.cloudflow.common.workflow.callback.handler.ApprovalResultHandler;
import com.cloudflow.crm.constant.CrmBusinessTypes;
import com.cloudflow.crm.constant.CrmConstants;
import com.cloudflow.crm.domain.CrmApproval;
import com.cloudflow.crm.mapper.CrmApprovalMapper;
import com.cloudflow.crm.service.ICrmCustomerService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/**
 * 客户领取 / 公海释放 审批回调。
 * 修复致命 Bug：统一调用 {@link CrmCustomerPoolDomainService} 原子同步 pool_flag、status、owner_id、pooled_time，
 * 校验 CLAIM_LIMIT 上限并写入 crm_customer_pool_log。
 */
@Slf4j
@Component
public class CrmCustomerClaimApprovalHandler extends AbstractCrmApprovalHandler implements ApprovalResultHandler {

    private final CrmCustomerPoolDomainService poolDomainService;
    private final ICrmCustomerService crmCustomerService;

    public CrmCustomerClaimApprovalHandler(CrmApprovalMapper approvalMapper,
                                           ObjectMapper objectMapper,
                                           CrmCustomerPoolDomainService poolDomainService,
                                           ICrmCustomerService crmCustomerService) {
        super(approvalMapper, objectMapper);
        this.poolDomainService = poolDomainService;
        this.crmCustomerService = crmCustomerService;
    }

    @Override
    public String getSupportedBusinessType() {
        return CrmBusinessTypes.CRM_CUSTOMER_CLAIM;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleApproved(ApprovalResultDTO dto) {
        CrmApproval approval = loadApproval(dto);
        if (!updateApprovalStatus(approval, dto, true)) {
            return;
        }
        Map<String, Object> payload = parsePayload(approval);
        Long customerId = toLong(payload.get("customerId"));
        String action = text(payload.get("action"));
        if (customerId == null) {
            return;
        }
        String reason = text(payload.get("reason"));
        String effectiveReason = (reason != null && !reason.isBlank())
                ? "审批通过(" + approval.getApprovalNo() + ")：" + reason
                : "审批通过(" + approval.getApprovalNo() + ")";
        if ("CLAIM".equalsIgnoreCase(action)) {
            poolDomainService.claimFromPool(
                    customerId,
                    approval.getApplicantId(),
                    approval.getApplicantName(),
                    approval.getDeptId(),
                    approval.getDeptName(),
                    effectiveReason,
                    WorkflowCallbackConstants.WORKFLOW_UPDATE_BY);
        } else {
            poolDomainService.releaseToPool(
                    customerId,
                    effectiveReason,
                    CrmConstants.PoolAction.RELEASE,
                    null,
                    WorkflowCallbackConstants.WORKFLOW_UPDATE_BY,
                    false);
        }
        crmCustomerService.refreshHealth(customerId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleRejected(ApprovalResultDTO dto) {
        updateApprovalStatus(loadApproval(dto), dto, false);
    }
}
