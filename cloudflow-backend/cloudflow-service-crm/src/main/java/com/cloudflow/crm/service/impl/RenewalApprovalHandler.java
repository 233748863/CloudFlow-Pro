package com.cloudflow.crm.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.workflow.callback.config.WorkflowCallbackConstants;
import com.cloudflow.common.workflow.callback.domain.ApprovalResultDTO;
import com.cloudflow.common.workflow.callback.handler.ApprovalResultHandler;
import com.cloudflow.common.workflow.callback.util.WorkflowCallbackInstanceGuard;
import com.cloudflow.crm.constant.CrmBusinessTypes;
import com.cloudflow.crm.constant.CrmConstants;
import com.cloudflow.crm.domain.CrmOpportunity;
import com.cloudflow.crm.domain.CrmReceivable;
import com.cloudflow.crm.domain.CrmRenewal;
import com.cloudflow.crm.mapper.CrmOpportunityMapper;
import com.cloudflow.crm.mapper.CrmReceivableMapper;
import com.cloudflow.crm.mapper.CrmRenewalMapper;
import com.cloudflow.crm.service.ICrmCustomerService;
import com.cloudflow.crm.service.remote.RemoteOaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 续约审批回调处理器：审批通过时自动生成续约商机、OA 合同草稿与 CRM 回款计划并回写关联 ID，闭合续约闭环。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RenewalApprovalHandler implements ApprovalResultHandler {

    private final CrmRenewalMapper renewalMapper;
    private final CrmOpportunityMapper opportunityMapper;
    private final CrmReceivableMapper receivableMapper;
    private final RemoteOaService remoteOaService;
    private final ICrmCustomerService crmCustomerService;

    @Override
    public String getSupportedBusinessType() {
        return CrmBusinessTypes.CRM_RENEWAL;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleApproved(ApprovalResultDTO dto) {
        CrmRenewal renewal = updateStatus(dto, CrmConstants.RenewalStatus.WON);
        if (renewal == null) {
            return;
        }
        Long renewedOpportunityId = renewal.getRenewedOpportunityId();
        if (renewedOpportunityId == null) {
            renewedOpportunityId = createRenewedOpportunity(renewal);
        }
        Long renewedContractId = renewal.getRenewedContractId();
        if (renewedContractId == null) {
            renewedContractId = createRenewedContractDraft(renewal);
        }
        createRenewedReceivablePlan(renewal, renewedContractId);

        if (renewedOpportunityId != null || renewedContractId != null) {
            renewal.setRenewedOpportunityId(renewedOpportunityId);
            renewal.setRenewedContractId(renewedContractId);
            renewal.setUpdateBy(WorkflowCallbackConstants.WORKFLOW_UPDATE_BY);
            renewal.setUpdateTime(LocalDateTime.now());
            renewalMapper.updateById(renewal);
        }
        crmCustomerService.refreshHealth(renewal.getCustomerId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleRejected(ApprovalResultDTO dto) {
        CrmRenewal renewal = updateStatus(dto, CrmConstants.RenewalStatus.LOST);
        if (renewal != null) {
            crmCustomerService.refreshHealth(renewal.getCustomerId());
        }
    }

    private CrmRenewal updateStatus(ApprovalResultDTO dto, String status) {
        CrmRenewal renewal = renewalMapper.selectById(dto.getBusinessId());
        if (renewal == null) {
            throw new IllegalStateException("未找到续约记录，businessId=" + dto.getBusinessId());
        }
        LambdaUpdateWrapper<CrmRenewal> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(CrmRenewal::getRenewalId, dto.getBusinessId())
                .eq(CrmRenewal::getInstanceId, dto.getProcessInstanceId())
                .set(CrmRenewal::getStatus, status)
                .set(CrmRenewal::getUpdateBy, WorkflowCallbackConstants.WORKFLOW_UPDATE_BY)
                .set(CrmRenewal::getUpdateTime, LocalDateTime.now());
        int updated = renewalMapper.update(null, wrapper);
        if (updated <= 0) {
            if (WorkflowCallbackInstanceGuard.shouldSkipStaleCallback(
                    "CRM续约", dto.getBusinessId(), renewal.getInstanceId(), dto.getProcessInstanceId())) {
                return null;
            }
            throw new IllegalStateException("CRM续约审批结果回写失败，businessId=" + dto.getBusinessId());
        }
        log.info("CRM 续约审批结果已回写: businessId={}, status={}, instanceId={}",
                dto.getBusinessId(), status, dto.getProcessInstanceId());
        return renewalMapper.selectById(dto.getBusinessId());
    }

    private Long createRenewedOpportunity(CrmRenewal renewal) {
        CrmOpportunity opportunity = new CrmOpportunity();
        opportunity.setTenantId(renewal.getTenantId());
        opportunity.setCustomerId(renewal.getCustomerId());
        opportunity.setCustomerName(renewal.getCustomerName());
        opportunity.setOpportunityName((StringUtils.hasText(renewal.getRenewalName())
                ? renewal.getRenewalName() : "客户续约") + " [续约]");
        opportunity.setStage(CrmConstants.OpportunityStage.WON);
        opportunity.setStatus("WON");
        BigDecimal amount = renewal.getRenewalAmount() != null ? renewal.getRenewalAmount() : BigDecimal.ZERO;
        opportunity.setExpectedAmount(amount);
        opportunity.setWinRate(new BigDecimal("100"));
        opportunity.setWeightedAmount(amount);
        opportunity.setOwnerId(renewal.getOwnerId());
        opportunity.setOwnerName(renewal.getOwnerName());
        opportunity.setExpectedSignDate(renewal.getExpectedSignDate() != null ? renewal.getExpectedSignDate() : LocalDate.now());
        opportunity.setSource("RENEWAL");
        opportunity.setStageChangedTime(LocalDateTime.now());
        opportunity.setStageDurationDays(0);
        opportunity.setRemark("由续约审批 #" + renewal.getRenewalId() + " 自动生成");
        opportunity.setDeleted(CrmConstants.DelFlag.NORMAL);
        opportunity.setVersion(0);
        opportunity.setCreateBy(WorkflowCallbackConstants.WORKFLOW_UPDATE_BY);
        opportunity.setCreateTime(LocalDateTime.now());
        opportunity.setUpdateBy(WorkflowCallbackConstants.WORKFLOW_UPDATE_BY);
        opportunity.setUpdateTime(LocalDateTime.now());
        opportunityMapper.insert(opportunity);
        return opportunity.getOpportunityId();
    }

    private Long createRenewedContractDraft(CrmRenewal renewal) {
        RemoteOaService.ContractDraftRequest request = new RemoteOaService.ContractDraftRequest();
        request.setContractName((StringUtils.hasText(renewal.getRenewalName())
                ? renewal.getRenewalName() : "CRM续约合同") + " [续约]");
        request.setCounterpartyName(renewal.getCustomerName());
        request.setContractType("SALES");
        request.setAmount(renewal.getRenewalAmount() != null ? renewal.getRenewalAmount() : BigDecimal.ZERO);
        request.setCurrency("CNY");
        request.setOwnerId(renewal.getOwnerId());
        request.setOwnerName(renewal.getOwnerName());
        request.setCustomerId(renewal.getCustomerId());
        request.setCustomerName(renewal.getCustomerName());
        request.setSourceType("CRM_RENEWAL");
        request.setSourceId(renewal.getRenewalId());
        request.setRemark("由 CRM 续约单 " + renewal.getRenewalNo() + " 审批通过自动生成");
        R<Long> response = remoteOaService.createContract("true", CrmConstants.SERVICE_NAME, request);
        if (response != null && response.isSuccess() && response.getData() != null) {
            return response.getData();
        }
        log.warn("续约审批通过生成 OA 合同草稿未返回合同ID: renewalId={}, msg={}",
                renewal.getRenewalId(), response != null ? response.getMsg() : "null");
        return null;
    }

    private void createRenewedReceivablePlan(CrmRenewal renewal, Long renewedContractId) {
        BigDecimal amount = renewal.getRenewalAmount() != null ? renewal.getRenewalAmount() : BigDecimal.ZERO;
        if (amount.signum() <= 0) {
            return;
        }
        CrmReceivable receivable = new CrmReceivable();
        receivable.setTenantId(renewal.getTenantId());
        receivable.setReceivableNo(Localize.nextNo(CrmConstants.NoPrefix.RECEIVABLE));
        receivable.setCustomerId(renewal.getCustomerId());
        receivable.setCustomerName(renewal.getCustomerName());
        receivable.setContractId(renewedContractId != null ? renewedContractId : renewal.getContractId());
        receivable.setContractNo(renewal.getContractNo());
        receivable.setReceivableName((StringUtils.hasText(renewal.getRenewalName())
                ? renewal.getRenewalName() : "续约") + " 回款计划");
        receivable.setPlannedAmount(amount);
        receivable.setReceivedAmount(BigDecimal.ZERO);
        receivable.setOutstandingAmount(amount);
        receivable.setDueDate(renewal.getExpectedSignDate() != null
                ? renewal.getExpectedSignDate().plusDays(30)
                : LocalDate.now().plusDays(30));
        receivable.setOwnerId(renewal.getOwnerId());
        receivable.setOwnerName(renewal.getOwnerName());
        receivable.setStatus(CrmConstants.ReceivableStatus.PLANNED);
        receivable.setInvoiceStatus(CrmConstants.InvoiceStatus.NONE);
        receivable.setRemark("由续约审批 #" + renewal.getRenewalId() + " 自动生成");
        receivable.setDeleted(CrmConstants.DelFlag.NORMAL);
        receivable.setVersion(0);
        receivable.setCreateBy(WorkflowCallbackConstants.WORKFLOW_UPDATE_BY);
        receivable.setCreateTime(LocalDateTime.now());
        receivable.setUpdateBy(WorkflowCallbackConstants.WORKFLOW_UPDATE_BY);
        receivable.setUpdateTime(LocalDateTime.now());
        receivableMapper.insert(receivable);
    }
}
