package com.cloudflow.crm.service.impl;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.datascope.DataScopeUtils;
import com.cloudflow.crm.constant.CrmConstants;
import com.cloudflow.crm.domain.CrmCustomer;
import com.cloudflow.crm.domain.CrmLead;
import com.cloudflow.crm.exception.CrmBusinessException;
import com.cloudflow.crm.mapper.CrmCustomerMapper;
import com.cloudflow.crm.mapper.CrmLeadMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Set;

/**
 * 线索单一生命周期评估与营销退订服务（已移除冗余 qualificationStatus，统一驱动 crm_lead.status）。
 */
@Service
@RequiredArgsConstructor
public class CrmLeadQualificationService {
    private static final Set<String> QUALIFICATION_TARGETS = Set.of(
            CrmConstants.LeadStatus.CONTACTED,
            CrmConstants.LeadStatus.QUALIFYING,
            CrmConstants.LeadStatus.QUALIFIED,
            CrmConstants.LeadStatus.DISQUALIFIED
    );

    private final CrmLeadMapper leads;
    private final CrmCustomerMapper customers;
    private final CrmReferenceService references;
    private final CrmAuditTrail audit;

    @Transactional(rollbackFor = Exception.class)
    public CrmLead qualify(Long id, String target, String explanation, Integer version) {
        references.lead(id);
        CrmLead lead = CrmRecordSupport.require(leads.lockById(id), "线索不存在");
        DataScopeUtils.assertOwnership(lead, CrmLead::getOwnerId, "线索");
        if (!Objects.equals(version, lead.getVersion())) {
            throw new CrmBusinessException("线索已修改，请刷新后重试");
        }
        if (lead.getConvertedCustomerId() != null || CrmConstants.LeadStatus.CONVERTED.equals(lead.getStatus())) {
            throw new CrmBusinessException("已转化线索不能重新评估");
        }
        if (!QUALIFICATION_TARGETS.contains(target)) {
            throw new CrmBusinessException("线索生命周期状态无效");
        }
        if (CrmConstants.LeadStatus.DISQUALIFIED.equals(lead.getStatus())
                && CrmConstants.LeadStatus.QUALIFIED.equals(target)) {
            throw new CrmBusinessException("不合格线索须先重新进入评估中(QUALIFYING)");
        }
        String normalizedExplanation = explanation;
        if (CrmConstants.LeadStatus.DISQUALIFIED.equals(target)) {
            normalizedExplanation = CrmRecordSupport.text(explanation, 500, "不合格原因");
        } else if (explanation != null && explanation.length() > 500) {
            throw new CrmBusinessException("评估说明不能超过500字");
        }
        boolean assessing = CrmConstants.LeadStatus.QUALIFYING.equals(target)
                || CrmConstants.LeadStatus.CONTACTED.equals(target);
        LocalDateTime now = LocalDateTime.now();
        int rows = leads.updateLeadQualification(
                id,
                target,
                assessing ? null : UserContext.getUserId(),
                assessing ? null : CrmRecordSupport.userName(),
                assessing ? null : now,
                CrmConstants.LeadStatus.DISQUALIFIED.equals(target) ? normalizedExplanation : null,
                version,
                CrmRecordSupport.userName(),
                now
        );
        CrmRecordSupport.saved(rows);
        audit.record("CRM_LEAD_QUALIFICATION", "CRM_LEAD:" + id,
                lead.getStatus() + "→" + target + ";" + normalizedExplanation, true);
        return leads.selectById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void unsubscribeLead(Long id, Integer flag, Integer version) {
        CrmLead lead = references.lead(id);
        DataScopeUtils.assertOwnership(lead, CrmLead::getOwnerId, "线索");
        int value = CrmRecordSupport.flag(flag);
        if (!Objects.equals(version, lead.getVersion())) {
            throw new CrmBusinessException("线索已修改，请刷新后重试");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = leads.updateLeadUnsubscribe(
                id, value, value == 1 ? now : null, version, CrmRecordSupport.userName(), now);
        CrmRecordSupport.saved(rows);
        audit.record("CRM_MARKETING_CONSENT", "CRM_LEAD:" + id, "退订=" + value, true);
    }

    @Transactional(rollbackFor = Exception.class)
    public void unsubscribeCustomer(Long id, Integer flag, Integer version) {
        CrmCustomer customer = references.customer(id);
        DataScopeUtils.assertOwnership(customer, CrmCustomer::getOwnerId, "客户");
        if (!Objects.equals(version, customer.getVersion())) {
            throw new CrmBusinessException("客户已修改，请刷新后重试");
        }
        int value = CrmRecordSupport.flag(flag);
        customer.setUnsubscribeFlag(value);
        customer.setUpdateBy(CrmRecordSupport.userName());
        customer.setUpdateTime(LocalDateTime.now());
        int rows = customers.updateCustomerOptimistic(customer);
        CrmRecordSupport.saved(rows);
        audit.record("CRM_MARKETING_CONSENT", "CRM_CUSTOMER:" + id, "退订=" + value, true);
    }
}
