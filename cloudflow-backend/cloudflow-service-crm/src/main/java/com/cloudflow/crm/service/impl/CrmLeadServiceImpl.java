package com.cloudflow.crm.service.impl;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.datascope.DataScopeUtils;
import com.cloudflow.common.sensitive.enums.SensitiveType;
import com.cloudflow.common.sensitive.utils.SensitiveUtils;
import com.cloudflow.common.event.core.BusinessEventEnvelope;
import com.cloudflow.common.event.outbox.OutboxPublisher;
import com.cloudflow.common.redis.lock.DistributedLock;
import com.cloudflow.common.statemachine.core.StateMachine;
import com.cloudflow.common.statemachine.core.StateMachineRegistry;
import com.cloudflow.crm.constant.CrmConstants;
import com.cloudflow.crm.domain.CrmContact;
import com.cloudflow.crm.domain.CrmCustomer;
import com.cloudflow.crm.domain.CrmLead;
import com.cloudflow.crm.domain.CrmOpportunity;
import com.cloudflow.crm.domain.CrmSalesStage;
import com.cloudflow.crm.domain.dto.CrmLeadConvertDTO;
import com.cloudflow.crm.domain.dto.CrmLeadQueryDTO;
import com.cloudflow.crm.domain.vo.HrEmployeeSummaryVO;
import com.cloudflow.crm.enums.CrmLeadEvent;
import com.cloudflow.crm.enums.CrmLeadStatus;
import com.cloudflow.crm.event.LeadConvertedEvent;
import com.cloudflow.crm.exception.CrmBusinessException;
import com.cloudflow.crm.mapper.CrmActivityMapper;
import com.cloudflow.crm.mapper.CrmCustomerMapper;
import com.cloudflow.crm.mapper.CrmLeadMapper;
import com.cloudflow.crm.service.ICrmContactService;
import com.cloudflow.crm.service.ICrmCustomerService;
import com.cloudflow.crm.service.ICrmLeadService;
import com.cloudflow.crm.service.ICrmOpportunityService;
import com.cloudflow.crm.service.opportunity.CrmSalesStageService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class CrmLeadServiceImpl extends CrmServiceSupport<CrmLeadMapper, CrmLead>
        implements ICrmLeadService {

    private final ICrmCustomerService crmCustomerService;
    private final CrmCustomerMapper customerMapper;
    private final CrmActivityMapper activityMapper;
    private final StateMachineRegistry stateMachineRegistry;
    private final OutboxPublisher outboxPublisher;
    private final ObjectMapper objectMapper;
    private final CrmProfileService profiles;
    private final CrmLeadScoreService scores;
    private final CrmRuleService rules;
    private final CrmReferenceService references;
    private final CrmAuditTrail audit;
    private final ICrmContactService contacts;
    private final ICrmOpportunityService opportunities;
    private final CrmAutoAssignmentEngine autoAssignmentEngine;
    private final CrmSalesStageService salesStageService;

    @Override
    public PageResult<CrmLead> queryPage(CrmLeadQueryDTO query, PageQuery pageQuery) {
        return PageResult.build(baseMapper.selectPageByDataScope(
                pageQuery.build(), query, DataScopeUtils.listScope("dept_id", "owner_id")));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean createLead(CrmLead lead) {
        validate(lead);
        CrmRecordSupport.create(lead, "leadId");
        lead.setQualifiedBy(null);
        lead.setQualifiedByName(null);
        lead.setQualifiedTime(null);
        lead.setDisqualifyReason(null);
        lead.setConvertedCustomerId(null);
        lead.setConvertedTime(null);
        lead.setStatus(CrmConstants.LeadStatus.NEW);

        boolean autoAssigned = false;
        if (lead.getOwnerId() == null) {
            CrmAutoAssignmentEngine.AssignmentResult assigned = autoAssignmentEngine.assignLead(
                    lead.getTenantId(), lead);
            if (assigned != null && assigned.ownerId() != null) {
                lead.setOwnerId(assigned.ownerId());
                autoAssigned = true;
            }
        }
        fillOwner(lead, autoAssigned);
        lead.setUnsubscribeFlag(CrmRecordSupport.flag(lead.getUnsubscribeFlag()));
        lead.setUnsubscribeTime(lead.getUnsubscribeFlag() == 1 ? now() : null);
        scores.score(lead);
        boolean saved = save(lead);
        if (saved && lead.getUnsubscribeFlag() == 1) {
            audit.record("CRM_MARKETING_CONSENT", "CRM_LEAD:" + lead.getLeadId(), "退订=1", true);
        }
        return saved;
    }

    @Override
    @Audit(name = "更新线索")
    @Transactional(rollbackFor = Exception.class)
    public boolean updateLead(CrmLead lead) {
        if (lead == null || lead.getLeadId() == null) {
            throw new IllegalArgumentException("线索ID不能为空");
        }
        validate(lead);
        CrmLead persisted = references.lead(lead.getLeadId());
        Integer expectedVersion = lead.getVersion() != null ? lead.getVersion() : persisted.getVersion();
        CrmRecordSupport.update(lead, persisted);
        lead.setQualifiedBy(persisted.getQualifiedBy());
        lead.setQualifiedByName(persisted.getQualifiedByName());
        lead.setQualifiedTime(persisted.getQualifiedTime());
        lead.setDisqualifyReason(persisted.getDisqualifyReason());
        lead.setMobile(lead.getMobile() == null
            ? persisted.getMobile()
            : SensitiveUtils.preserveIfMasked(lead.getMobile(), persisted.getMobile(), SensitiveType.PHONE));
        lead.setPhone(lead.getPhone() == null
            ? persisted.getPhone()
            : SensitiveUtils.preserveIfMasked(lead.getPhone(), persisted.getPhone(), SensitiveType.PHONE));
        lead.setEmail(lead.getEmail() == null
            ? persisted.getEmail()
            : SensitiveUtils.preserveIfMasked(lead.getEmail(), persisted.getEmail(), SensitiveType.EMAIL));
        if (lead.getOwnerId() == null) {
            lead.setOwnerId(persisted.getOwnerId());
        }
        if (!Objects.equals(lead.getOwnerId(), persisted.getOwnerId())
                && !cn.dev33.satoken.stp.StpUtil.hasPermission("crm:lead:assign")) {
            throw new IllegalArgumentException("无权调整线索负责人");
        }
        fillOwner(lead, false);
        if (lead.getUnsubscribeFlag() == null) {
            lead.setUnsubscribeFlag(persisted.getUnsubscribeFlag());
        }
        lead.setUnsubscribeFlag(CrmRecordSupport.flag(lead.getUnsubscribeFlag()));
        boolean consentChanged = !Objects.equals(lead.getUnsubscribeFlag(), persisted.getUnsubscribeFlag());
        lead.setUnsubscribeTime(lead.getUnsubscribeFlag() == 1
                ? (consentChanged ? now() : persisted.getUnsubscribeTime())
                : null);
        scores.score(lead);
        DataScopeUtils.assertOwnership(persisted, CrmLead::getOwnerId, "线索");
        lead.setTenantId(persisted.getTenantId());
        lead.setLeadNo(persisted.getLeadNo());
        if (persisted.getConvertedCustomerId() != null) {
            lead.setConvertedCustomerId(persisted.getConvertedCustomerId());
            lead.setConvertedTime(persisted.getConvertedTime());
            lead.setStatus(CrmConstants.LeadStatus.CONVERTED);
        } else {
            lead.setStatus(persisted.getStatus());
        }
        lead.setUpdateBy(currentUserName());
        lead.setUpdateTime(now());

        int rows = baseMapper.updateLeadOptimistic(lead, expectedVersion);
        if (rows <= 0) {
            throw new CrmBusinessException("线索已被修改，请刷新后重试");
        }
        if (consentChanged) {
            audit.record("CRM_MARKETING_CONSENT", "CRM_LEAD:" + lead.getLeadId(),
                    "退订=" + lead.getUnsubscribeFlag(), true);
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @DistributedLock(key = "'lead:' + #request.leadId")
    public Long convertLead(CrmLeadConvertDTO request) {
        if (request == null || request.getLeadId() == null) {
            throw new IllegalArgumentException("线索ID不能为空");
        }
        references.lead(request.getLeadId());
        CrmLead lead = CrmRecordSupport.require(baseMapper.lockById(request.getLeadId()), "线索不存在");
        DataScopeUtils.assertOwnership(lead, CrmLead::getOwnerId, "线索");
        if (!CrmConstants.DelFlag.NORMAL.equals(lead.getDeleted())) {
            throw new IllegalArgumentException("线索不存在");
        }
        if (lead.getConvertedCustomerId() != null) {
            return lead.getConvertedCustomerId();
        }
        rules.evaluate("crm.lead.qualify.required", "BLOCK", "CRM_LEAD_CONVERT", lead.getLeadId(),
                CrmConstants.LeadStatus.QUALIFIED.equals(lead.getStatus()) ? BigDecimal.ZERO : BigDecimal.ONE,
                BigDecimal.ZERO, false, "线索尚未通过资质评估，请先完成评估");

        StateMachine<CrmLeadStatus, CrmLeadEvent> stateMachine = stateMachineRegistry.require("CrmLead");
        CrmLeadStatus currentStatus = CrmLeadStatus.valueOf(lead.getStatus());
        CrmLeadStatus newStatus = stateMachine.fire(currentStatus, CrmLeadEvent.CONVERT);

        CrmCustomer persistedCustomer;
        if (request.getExistingCustomerId() != null) {
            persistedCustomer = crmCustomerService.getAccessibleCustomer(request.getExistingCustomerId());
            if (!CrmConstants.DelFlag.NORMAL.equals(persistedCustomer.getDeleted())) {
                throw new IllegalArgumentException("目标合并客户不存在或已删除");
            }
        } else {
            CrmCustomer customer = new CrmCustomer();
            customer.setCustomerName(StringUtils.hasText(request.getCustomerName())
                    ? request.getCustomerName() : defaultCustomerName(lead));
            customer.setCustomerType(request.getCustomerType());
            customer.setIndustry(StringUtils.hasText(request.getIndustry()) ? request.getIndustry() : lead.getIndustry());
            customer.setSource(StringUtils.hasText(request.getSource()) ? request.getSource() : lead.getSource());
            customer.setCustomerTags(request.getCustomerTags());
            customer.setOwnerId(request.getOwnerId() != null ? request.getOwnerId() : lead.getOwnerId());
            customer.setOwnerName(StringUtils.hasText(request.getOwnerName()) ? request.getOwnerName() : lead.getOwnerName());
            customer.setDeptId(lead.getDeptId());
            customer.setDeptName(lead.getDeptName());
            customer.setPhone(StringUtils.hasText(request.getPhone())
                    ? request.getPhone() : firstNonBlank(lead.getMobile(), lead.getPhone()));
            customer.setEmail(StringUtils.hasText(request.getEmail()) ? request.getEmail() : lead.getEmail());
            customer.setWebsite(StringUtils.hasText(request.getWebsite()) ? request.getWebsite() : lead.getWebsite());
            customer.setProvince(request.getProvince());
            customer.setCity(request.getCity());
            customer.setAddress(request.getAddress());
            customer.setCreditCode(request.getCreditCode());
            customer.setRemark(buildConvertedRemark(lead, request.getRemark()));
            CrmProfileService.mapLeadToCustomer(lead, customer);
            crmCustomerService.createCustomer(customer);

            persistedCustomer = customerMapper.selectByTenantAndCustomerCode(
                    currentTenantId(), customer.getCustomerCode());
            if (persistedCustomer == null || persistedCustomer.getCustomerId() == null) {
                throw new IllegalStateException("线索转客户失败");
            }
        }

        CrmContact contact = new CrmContact();
        if (StringUtils.hasText(lead.getContactName())) {
            contact.setCustomerId(persistedCustomer.getCustomerId());
            contact.setContactName(lead.getContactName());
            contact.setMobile(lead.getMobile());
            contact.setPhone(lead.getPhone());
            contact.setEmail(lead.getEmail());
            contact.setPosition(lead.getJobTitle());
            contact.setPrimaryFlag(request.getExistingCustomerId() != null ? 0 : 1);
            if (!contacts.createContact(contact)) {
                throw new IllegalStateException("转化联系人创建失败");
            }
        }

        Long createdOpportunityId = null;
        if (Boolean.TRUE.equals(request.getCreateOpportunity())) {
            CrmOpportunity opportunity = new CrmOpportunity();
            opportunity.setCustomerId(persistedCustomer.getCustomerId());
            opportunity.setContactId(contact.getContactId());
            opportunity.setContactName(contact.getContactName());
            opportunity.setCampaignId(lead.getCampaignId());
            opportunity.setSource(lead.getSource());
            opportunity.setOwnerId(persistedCustomer.getOwnerId());
            opportunity.setOpportunityName(StringUtils.hasText(request.getOpportunityName())
                    ? request.getOpportunityName() : lead.getLeadName());
            opportunity.setExpectedAmount(CrmRecordSupport.money(request.getExpectedAmount(), "预计金额"));
            opportunity.setExpectedSignDate(request.getExpectedSignDate());
            List<CrmSalesStage> activeStages = salesStageService.options();
            for (CrmSalesStage stage : activeStages) {
                if (!Integer.valueOf(1).equals(stage.getIsWonFlag())
                        && !Integer.valueOf(1).equals(stage.getIsLostFlag())) {
                    opportunity.setStage(stage.getStageCode());
                    if (stage.getDefaultWinRate() != null) {
                        opportunity.setWinRate(stage.getDefaultWinRate());
                    }
                    break;
                }
            }
            if (!opportunities.createOpportunity(opportunity)) {
                throw new IllegalStateException("转化商机创建失败");
            }
            createdOpportunityId = opportunity.getOpportunityId();
        }

        activityMapper.migrateLeadActivitiesToCustomer(
                lead.getTenantId(),
                lead.getLeadId(),
                persistedCustomer.getCustomerId(),
                persistedCustomer.getCustomerName(),
                createdOpportunityId,
                currentUserName());

        lead.setConvertedCustomerId(persistedCustomer.getCustomerId());
        lead.setConvertedTime(now());
        lead.setStatus(newStatus.name());
        lead.setUpdateBy(currentUserName());
        lead.setUpdateTime(now());
        if (!updateById(lead)) {
            throw new IllegalStateException("线索已修改，转化已回滚");
        }

        LeadConvertedEvent event = new LeadConvertedEvent();
        event.setLeadId(lead.getLeadId());
        event.setLeadNo(lead.getLeadNo());
        event.setLeadName(lead.getLeadName());
        event.setCustomerId(persistedCustomer.getCustomerId());
        event.setCustomerName(persistedCustomer.getCustomerName());
        event.setCustomerType(persistedCustomer.getCustomerType());
        event.setOriginalOwnerId(lead.getOwnerId());
        event.setOriginalOwnerName(lead.getOwnerName());
        event.setNewOwnerId(persistedCustomer.getOwnerId());
        event.setNewOwnerName(persistedCustomer.getOwnerName());
        event.setConvertedAt(now());

        try {
            BusinessEventEnvelope envelope = BusinessEventEnvelope.builder()
                    .eventType("LEAD_CONVERTED")
                    .sourceModule("cloudflow-crm")
                    .sourceId(lead.getLeadId())
                    .tenantId(CrmRecordSupport.tenantId())
                    .payload(objectMapper.writeValueAsString(event))
                    .build();
            outboxPublisher.publish(envelope);
        } catch (Exception e) {
            throw new IllegalStateException("线索转化事件发布失败", e);
        }

        return persistedCustomer.getCustomerId();
    }

    private void validate(CrmLead lead) {
        if (lead == null) {
            throw new IllegalArgumentException("线索不能为空");
        }
        if (!StringUtils.hasText(lead.getLeadName())) {
            throw new IllegalArgumentException("线索名称不能为空");
        }
        profiles.validate(lead.getTerritoryId(), lead.getMarketSegment(),
                lead.getEmployeeScale(), lead.getAnnualRevenue(), lead.getCampaignId());
        if (!StringUtils.hasText(lead.getLeadNo())) {
            lead.setLeadNo(Localize.nextNo(CrmConstants.NoPrefix.LEAD));
        }
        if (!StringUtils.hasText(lead.getStatus())) {
            lead.setStatus(CrmConstants.LeadStatus.NEW);
        }
    }

    private String defaultCustomerName(CrmLead lead) {
        return StringUtils.hasText(lead.getCompanyName()) ? lead.getCompanyName() : lead.getLeadName();
    }

    private void fillOwner(CrmLead lead, boolean autoAssigned) {
        Long currentId = UserContext.getUserId();
        if (lead.getOwnerId() == null) {
            lead.setOwnerId(currentId);
        }
        if (Objects.equals(lead.getOwnerId(), currentId)) {
            lead.setOwnerName(currentUserName());
            lead.setDeptId(UserContext.getDeptId());
            lead.setDeptName(UserContext.getDeptName());
        } else {
            if (!autoAssigned && lead.getLeadId() == null
                    && !cn.dev33.satoken.stp.StpUtil.hasPermission("crm:lead:assign")) {
                throw new IllegalArgumentException("无权给他人创建线索");
            }
            HrEmployeeSummaryVO owner = references.user(lead.getOwnerId());
            lead.setOwnerName(owner.getEmployeeName());
            lead.setDeptId(owner.getDeptId());
            lead.setDeptName(owner.getDeptName());
        }
    }

    private String firstNonBlank(String first, String second) {
        if (StringUtils.hasText(first)) {
            return first;
        }
        return StringUtils.hasText(second) ? second : null;
    }

    private String buildConvertedRemark(CrmLead lead, String remark) {
        String leadRemark = StringUtils.hasText(lead.getRemark()) ? lead.getRemark() : null;
        if (!StringUtils.hasText(remark)) {
            return leadRemark;
        }
        if (!StringUtils.hasText(leadRemark)) {
            return remark;
        }
        return leadRemark + "；" + remark;
    }
}
