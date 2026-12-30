package com.cloudflow.crm.service.impl;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.crm.config.CrmEventStreamConstants;
import com.cloudflow.crm.constant.CrmConstants;
import com.cloudflow.crm.domain.CrmActivity;
import com.cloudflow.crm.domain.CrmCustomer;
import com.cloudflow.crm.domain.CrmHandoverTask;
import com.cloudflow.crm.domain.CrmLead;
import com.cloudflow.crm.domain.CrmOpportunity;
import com.cloudflow.crm.domain.CrmQuote;
import com.cloudflow.crm.domain.CrmReceivable;
import com.cloudflow.crm.domain.CrmRenewal;
import com.cloudflow.crm.domain.CrmServiceTicket;
import com.cloudflow.crm.mapper.CrmActivityMapper;
import com.cloudflow.crm.mapper.CrmCustomerMapper;
import com.cloudflow.crm.mapper.CrmHandoverTaskMapper;
import com.cloudflow.crm.mapper.CrmLeadMapper;
import com.cloudflow.crm.mapper.CrmOpportunityMapper;
import com.cloudflow.crm.mapper.CrmQuoteMapper;
import com.cloudflow.crm.mapper.CrmReceivableMapper;
import com.cloudflow.crm.mapper.CrmRenewalMapper;
import com.cloudflow.crm.mapper.CrmServiceTicketMapper;
import com.cloudflow.crm.service.CrmEventPublisher;
import com.cloudflow.crm.service.ICrmHandoverTaskService;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.crm.service.deal.CrmDealHandoverService;
import com.cloudflow.crm.service.deal.CrmDealMemberResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class CrmHandoverTaskServiceImpl implements ICrmHandoverTaskService {

    private final CrmHandoverTaskMapper handoverTaskMapper;
    private final CrmLeadMapper leadMapper;
    private final CrmCustomerMapper customerMapper;
    private final CrmOpportunityMapper opportunityMapper;
    private final CrmQuoteMapper quoteMapper;
    private final CrmReceivableMapper receivableMapper;
    private final CrmRenewalMapper renewalMapper;
    private final CrmServiceTicketMapper serviceTicketMapper;
    private final CrmActivityMapper activityMapper;
    private final CrmDealHandoverService dealHandover;
    private final CrmDealMemberResolver dealMembers;
    private final CrmEventPublisher crmEventPublisher;

    @Override
    @Audit(name = "处理离职客户业务交接")
    @Transactional(rollbackFor = Exception.class)
    public int generateForEmployeeLeft(Long tenantId, Long fromOwnerUserId, String fromOwnerName, Long fromDeptId,
                                       String eventId, Long successorUserId) {
        if (fromOwnerUserId == null) {
            return 0;
        }
        Long effectiveTenantId = resolveTenantId(tenantId);
        if (!java.util.Objects.equals(effectiveTenantId, CrmRecordSupport.tenantId())) throw new IllegalArgumentException("交接租户与当前身份不一致");
        if (java.util.Objects.equals(fromOwnerUserId, successorUserId)) throw new IllegalArgumentException("接任人不能与原负责人相同");
        if (successorUserId != null) {
            CrmHandoverTask completed = handoverTaskMapper.selectCompletedAutoReassign(effectiveTenantId, fromOwnerUserId);
            if (completed != null) {
                if (!java.util.Objects.equals(successorUserId, completed.getToOwnerId())) {
                    throw new IllegalArgumentException("此离职交接已经完成，不能改为另一接任人");
                }
                return 0;
            }
        }
        String successorOwnerName = resolveSuccessorName(successorUserId);
        if (successorUserId != null && StringUtils.hasText(successorOwnerName)) {
            return autoReassignAll(effectiveTenantId, fromOwnerUserId, fromOwnerName, fromDeptId, eventId,
                    successorUserId, successorOwnerName);
        }

        List<CrmHandoverTask> pending = new ArrayList<>();

        List<CrmLead> leads = leadMapper.selectOpenByOwnerId(fromOwnerUserId);
        for (CrmLead lead : leads) {
            pending.add(buildTask(effectiveTenantId, "CRM_LEAD", lead.getLeadId(), lead.getLeadName(),
                    fromOwnerUserId, fromOwnerName, fromDeptId, eventId));
        }

        List<CrmCustomer> customers = customerMapper.selectByOwnerId(fromOwnerUserId);
        for (CrmCustomer customer : customers) {
            pending.add(buildTask(effectiveTenantId, "CRM_CUSTOMER", customer.getCustomerId(), customer.getCustomerName(),
                    fromOwnerUserId, fromOwnerName, fromDeptId, eventId));
        }

        List<CrmOpportunity> opportunities = opportunityMapper.selectOpenByOwnerId(effectiveTenantId, fromOwnerUserId);
        for (CrmOpportunity opportunity : opportunities) {
            pending.add(buildTask(effectiveTenantId, "CRM_OPPORTUNITY", opportunity.getOpportunityId(), opportunity.getOpportunityName(),
                    fromOwnerUserId, fromOwnerName, fromDeptId, eventId));
        }

        List<CrmQuote> quotes = quoteMapper.selectActiveByOwnerId(effectiveTenantId, fromOwnerUserId);
        for (CrmQuote quote : quotes) {
            pending.add(buildTask(effectiveTenantId, "CRM_QUOTE", quote.getQuoteId(), quote.getQuoteName(),
                    fromOwnerUserId, fromOwnerName, fromDeptId, eventId));
        }

        List<CrmReceivable> receivables = receivableMapper.selectUnreceivedByOwnerId(effectiveTenantId, fromOwnerUserId);
        for (CrmReceivable receivable : receivables) {
            pending.add(buildTask(effectiveTenantId, "CRM_RECEIVABLE", receivable.getReceivableId(), receivable.getReceivableName(),
                    fromOwnerUserId, fromOwnerName, fromDeptId, eventId));
        }

        List<CrmRenewal> renewals = renewalMapper.selectOpenByOwnerId(fromOwnerUserId);
        for (CrmRenewal renewal : renewals) {
            pending.add(buildTask(effectiveTenantId, "CRM_RENEWAL", renewal.getRenewalId(), renewal.getRenewalName(),
                    fromOwnerUserId, fromOwnerName, fromDeptId, eventId));
        }

        List<CrmServiceTicket> tickets = serviceTicketMapper.selectOpenByOwnerId(fromOwnerUserId);
        for (CrmServiceTicket ticket : tickets) {
            pending.add(buildTask(effectiveTenantId, "CRM_SERVICE_TICKET", ticket.getTicketId(), ticket.getTicketTitle(),
                    fromOwnerUserId, fromOwnerName, fromDeptId, eventId));
        }

        List<CrmActivity> activities = activityMapper.selectActiveByOwnerId(fromOwnerUserId);
        for (CrmActivity activity : activities) {
            pending.add(buildTask(effectiveTenantId, "CRM_ACTIVITY", activity.getActivityId(), activity.getSubject(),
                    fromOwnerUserId, fromOwnerName, fromDeptId, eventId));
        }

        int created = 0;
        for (CrmHandoverTask task : pending) {
            if (!java.util.Objects.equals(fromOwnerUserId, handoverTaskMapper.lockBusinessOwner(effectiveTenantId, task.getBusinessType(), task.getBusinessId()))) continue;
            if (existsPending(effectiveTenantId, task.getBusinessType(), task.getBusinessId(), task.getFromOwnerId())) {
                continue;
            }
            handoverTaskMapper.insert(task);
            created++;
        }

        log.info("employee offboard CRM handover generated, tenantId={}, userId={}, lead={}, customer={}, opportunity={}, quote={}, receivable={}, renewal={}, ticket={}, created={}",
                effectiveTenantId, fromOwnerUserId, leads.size(), customers.size(), opportunities.size(),
                quotes.size(), receivables.size(), renewals.size(), tickets.size(), created);
        return created;
    }

    private int autoReassignAll(Long tenantId, Long fromOwnerUserId, String fromOwnerName, Long fromDeptId,
                                String eventId, Long successorUserId, String successorOwnerName) {
        handoverTaskMapper.lockPendingByOwner(tenantId, fromOwnerUserId);
        CrmHandoverTask summary = buildTask(tenantId, "AUTO_REASSIGN", 0L, "employee-offboard-auto-reassign",
                fromOwnerUserId, fromOwnerName, fromDeptId, eventId);
        summary.setStatus("REASSIGNED");
        summary.setToOwnerId(successorUserId);
        summary.setToOwnerName(successorOwnerName);
        CrmRecordSupport.saved(handoverTaskMapper.insert(summary));
        int updated = 0;
        LocalDateTime now = LocalDateTime.now();
        List<CrmCustomer> reassignedCustomers = customerMapper.selectByOwnerId(fromOwnerUserId);
        updated += leadMapper.reassignOwnerBatch(fromOwnerUserId, successorUserId, successorOwnerName, "hr-employee-left", now);
        updated += customerMapper.reassignOwnerBatch(fromOwnerUserId, successorUserId, successorOwnerName, "hr-employee-left", now);
        publishCustomerOwnerChangedBatch(tenantId, reassignedCustomers, fromOwnerUserId, fromOwnerName,
                successorUserId, successorOwnerName, "AUTO_REASSIGN");
        for (CrmOpportunity opportunity : opportunityMapper.selectOpenByOwnerId(tenantId, fromOwnerUserId)) {
            updated += dealHandover.transfer("OPPORTUNITY", opportunity.getOpportunityId(), fromOwnerUserId, successorUserId);
        }
        for (CrmQuote quote : quoteMapper.selectActiveByOwnerId(tenantId, fromOwnerUserId)) {
            updated += dealHandover.transfer("QUOTE", quote.getQuoteId(), fromOwnerUserId, successorUserId);
        }
        for (CrmReceivable receivable : receivableMapper.selectUnreceivedByOwnerId(tenantId, fromOwnerUserId)) {
            updated += dealHandover.transfer("RECEIVABLE", receivable.getReceivableId(), fromOwnerUserId, successorUserId);
        }
        updated += renewalMapper.reassignOwnerBatch(fromOwnerUserId, successorUserId, successorOwnerName, "hr-employee-left", now);
        updated += serviceTicketMapper.reassignOwnerBatch(fromOwnerUserId, successorUserId, successorOwnerName, "hr-employee-left", now);
        updated += activityMapper.reassignOwnerBatch(fromOwnerUserId, successorUserId, successorOwnerName, "hr-employee-left", now);

        for (CrmHandoverTask task : handoverTaskMapper.lockPendingByOwner(tenantId, fromOwnerUserId)) {
            if (!java.util.Objects.equals(successorUserId, businessOwner(task))) continue;
            task.setStatus("REASSIGNED");
            task.setToOwnerId(successorUserId);
            task.setToOwnerName(successorOwnerName);
            task.setRemark("离职自动交接已核对实际负责人，历史业绩不变");
            task.setUpdateBy("hr-employee-left");
            task.setUpdateTime(LocalDateTime.now());
            CrmRecordSupport.saved(handoverTaskMapper.updateById(task));
        }
        summary.setRemark("employee offboard auto reassign processed records=" + updated);
        CrmRecordSupport.saved(handoverTaskMapper.updateById(summary));
        log.info("employee offboard CRM auto-reassign completed, tenantId={}, fromUserId={}, toUserId={}, updated={}",
                tenantId, fromOwnerUserId, successorUserId, updated);
        return updated;
    }

    private Long businessOwner(CrmHandoverTask task) {
        return switch (task.getBusinessType()) {
            case "CRM_LEAD" -> {
                CrmLead record = leadMapper.selectById(task.getBusinessId());
                yield record != null && CrmConstants.DelFlag.NORMAL.equals(record.getDeleted()) ? record.getOwnerId() : null;
            }
            case "CRM_CUSTOMER" -> {
                CrmCustomer record = customerMapper.selectById(task.getBusinessId());
                yield record != null && CrmConstants.DelFlag.NORMAL.equals(record.getDeleted()) ? record.getOwnerId() : null;
            }
            case "CRM_OPPORTUNITY" -> {
                CrmOpportunity record = opportunityMapper.selectById(task.getBusinessId());
                yield record != null && CrmConstants.DelFlag.NORMAL.equals(record.getDeleted()) ? record.getOwnerId() : null;
            }
            case "CRM_QUOTE" -> {
                CrmQuote record = quoteMapper.selectById(task.getBusinessId());
                yield record != null && CrmConstants.DelFlag.NORMAL.equals(record.getDeleted()) ? record.getOwnerId() : null;
            }
            case "CRM_RECEIVABLE" -> {
                CrmReceivable record = receivableMapper.selectById(task.getBusinessId());
                yield record != null && CrmConstants.DelFlag.NORMAL.equals(record.getDeleted()) ? record.getOwnerId() : null;
            }
            case "CRM_RENEWAL" -> {
                CrmRenewal record = renewalMapper.selectById(task.getBusinessId());
                yield record != null && CrmConstants.DelFlag.NORMAL.equals(record.getDeleted()) ? record.getOwnerId() : null;
            }
            case "CRM_SERVICE_TICKET" -> {
                CrmServiceTicket record = serviceTicketMapper.selectById(task.getBusinessId());
                yield record != null && CrmConstants.DelFlag.NORMAL.equals(record.getDeleted()) ? record.getOwnerId() : null;
            }
            case "CRM_ACTIVITY" -> {
                CrmActivity record = activityMapper.selectById(task.getBusinessId());
                yield record != null && CrmConstants.DelFlag.NORMAL.equals(record.getDeleted()) ? record.getOwnerId() : null;
            }
            default -> null;
        };
    }

    @Override
    public List<CrmHandoverTask> listPending(Long fromOwnerId) {
        return handoverTaskMapper.selectPendingTasks(fromOwnerId);
    }

    @Override
    @Audit(name = "确认客户业务交接")
    @Transactional(rollbackFor = Exception.class)
    public int reassign(Long handoverId, Long toOwnerUserId, String toOwnerName, String remark) {
        if (handoverId == null || toOwnerUserId == null) {
            throw new IllegalArgumentException("handoverId and toOwnerUserId must not be null");
        }
        CrmHandoverTask task = handoverTaskMapper.lockById(handoverId);
        if (task == null || !CrmConstants.DelFlag.NORMAL.equals(task.getDeleted())) {
            throw new IllegalArgumentException("handover task not found");
        }
        if (!"PENDING".equals(task.getStatus())) {
            throw new IllegalArgumentException("only pending handover task can be reassigned");
        }
        if (!java.util.Objects.equals(task.getTenantId(), CrmRecordSupport.tenantId())) throw new IllegalArgumentException("交接任务不存在或无权访问");
        if (java.util.Objects.equals(task.getFromOwnerId(), toOwnerUserId)) throw new IllegalArgumentException("接任人不能与原负责人相同");
        String trustedOwnerName = resolveSuccessorName(toOwnerUserId);

        int updated = reassignBusinessOwner(task, toOwnerUserId, trustedOwnerName);
        if (updated <= 0) {
            throw new IllegalArgumentException("business object not found or already closed: " + task.getBusinessType());
        }

        task.setStatus("REASSIGNED");
        task.setToOwnerId(toOwnerUserId);
        task.setToOwnerName(trustedOwnerName);
        if (StringUtils.hasText(remark)) {
            task.setRemark(remark);
        }
        task.setUpdateTime(LocalDateTime.now());
        task.setUpdateBy("crm-handover");
        CrmRecordSupport.saved(handoverTaskMapper.updateById(task));
        return 1;
    }

    @Override
    @Audit(name = "关闭客户业务交接")
    @Transactional(rollbackFor = Exception.class)
    public int close(Long handoverId, String remark) {
        CrmHandoverTask task = handoverTaskMapper.lockById(handoverId);
        if (task == null || !CrmConstants.DelFlag.NORMAL.equals(task.getDeleted())) {
            throw new IllegalArgumentException("handover task not found");
        }
        if (!java.util.Objects.equals(task.getTenantId(), CrmRecordSupport.tenantId())) throw new IllegalArgumentException("交接任务不存在或无权访问");
        if (!"PENDING".equals(task.getStatus())) throw new IllegalArgumentException("只能关闭待处理交接任务");
        task.setStatus("CLOSED");
        if (StringUtils.hasText(remark)) {
            task.setRemark(remark);
        }
        task.setUpdateTime(LocalDateTime.now());
        task.setUpdateBy("crm-handover");
        CrmRecordSupport.saved(handoverTaskMapper.updateById(task));
        return 1;
    }

    private int reassignBusinessOwner(CrmHandoverTask task, Long toOwnerUserId, String toOwnerName) {
        String businessType = task.getBusinessType();
        LocalDateTime now = LocalDateTime.now();
        if ("CRM_LEAD".equals(businessType)) {
            return leadMapper.reassignOwnerById(
                    task.getBusinessId(), task.getFromOwnerId(), toOwnerUserId, toOwnerName, "crm-handover", now);
        }
        if ("CRM_CUSTOMER".equals(businessType)) {
            int updated = customerMapper.reassignOwnerById(
                    task.getBusinessId(), task.getFromOwnerId(), toOwnerUserId, toOwnerName, "crm-handover", now);
            if (updated > 0) {
                publishCustomerOwnerChanged(task.getTenantId(), task.getBusinessId(), task.getBusinessName(),
                        task.getFromOwnerId(), task.getFromOwnerName(), toOwnerUserId, toOwnerName, "HANDOVER");
            }
            return updated;
        }
        if ("CRM_OPPORTUNITY".equals(businessType)) return dealHandover.transfer("OPPORTUNITY", task.getBusinessId(), task.getFromOwnerId(), toOwnerUserId);
        if ("CRM_QUOTE".equals(businessType)) return dealHandover.transfer("QUOTE", task.getBusinessId(), task.getFromOwnerId(), toOwnerUserId);
        if ("CRM_RECEIVABLE".equals(businessType)) return dealHandover.transfer("RECEIVABLE", task.getBusinessId(), task.getFromOwnerId(), toOwnerUserId);
        if ("CRM_RENEWAL".equals(businessType)) {
            return renewalMapper.reassignOwnerById(
                    task.getBusinessId(), task.getFromOwnerId(), toOwnerUserId, toOwnerName, "crm-handover", now);
        }
        if ("CRM_SERVICE_TICKET".equals(businessType)) {
            return serviceTicketMapper.reassignOwnerById(
                    task.getBusinessId(), task.getFromOwnerId(), toOwnerUserId, toOwnerName, "crm-handover", now);
        }
        if ("CRM_ACTIVITY".equals(businessType)) {
            return activityMapper.reassignOwnerById(
                    task.getBusinessId(), task.getFromOwnerId(), toOwnerUserId, toOwnerName, "crm-handover", now);
        }
        throw new IllegalArgumentException("unsupported businessType: " + businessType);
    }

    private boolean existsPending(Long tenantId, String businessType, Long businessId, Long fromOwnerId) {
        return handoverTaskMapper.countPendingTask(tenantId, businessType, businessId, fromOwnerId) > 0;
    }

    private String resolveSuccessorName(Long successorUserId) {
        if (successorUserId == null) {
            return null;
        }
        return dealMembers.resolve(List.of(new CrmDealMemberResolver.Assignment(successorUserId, "OWNER", java.math.BigDecimal.ONE, null))).owner().name();
    }

    private CrmHandoverTask buildTask(Long tenantId, String businessType, Long businessId, String businessName,
                                      Long fromOwnerId, String fromOwnerName, Long fromDeptId, String eventId) {
        CrmHandoverTask task = new CrmHandoverTask();
        task.setTenantId(resolveTenantId(tenantId));
        task.setFromOwnerId(fromOwnerId);
        task.setFromOwnerName(fromOwnerName);
        task.setFromDeptId(fromDeptId);
        task.setBusinessType(businessType);
        task.setBusinessId(businessId);
        task.setBusinessName(businessName);
        task.setStatus("PENDING");
        task.setTriggerSource("EMPLOYEE_LEFT");
        task.setTriggerEventId(eventId);
        task.setDeleted(CrmConstants.DelFlag.NORMAL);
        task.setCreateBy("hr-employee-left");
        task.setUpdateBy("hr-employee-left");
        return task;
    }

    private Long resolveTenantId(Long tenantId) {
        if (tenantId != null) {
            return tenantId;
        }
        Long contextTenantId = UserContext.getTenantId();
        if (contextTenantId != null) {
            return contextTenantId;
        }
        throw new IllegalArgumentException("tenantId不能为空");
    }

    private void publishCustomerOwnerChangedBatch(Long tenantId, List<CrmCustomer> customers,
                                                  Long fromOwnerId, String fromOwnerName,
                                                  Long toOwnerId, String toOwnerName, String action) {
        if (customers == null || customers.isEmpty()) {
            return;
        }
        for (CrmCustomer customer : customers) {
            publishCustomerOwnerChanged(resolveTenantId(customer.getTenantId() != null ? customer.getTenantId() : tenantId),
                    customer.getCustomerId(), customer.getCustomerName(), fromOwnerId, fromOwnerName, toOwnerId, toOwnerName, action);
        }
    }

    private void publishCustomerOwnerChanged(Long tenantId, Long customerId, String customerName,
                                             Long fromOwnerId, String fromOwnerName,
                                             Long toOwnerId, String toOwnerName, String action) {
        if (customerId == null) {
            return;
        }
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("customerId", customerId);
        fields.put("customerName", customerName);
        fields.put("action", action);
        fields.put("fromOwnerId", fromOwnerId);
        fields.put("fromOwnerName", fromOwnerName);
        fields.put("toOwnerId", toOwnerId);
        fields.put("toOwnerName", toOwnerName);
        crmEventPublisher.publish(CrmEventStreamConstants.EVENT_CUSTOMER_OWNER_CHANGED,
                resolveTenantId(tenantId), fields);
    }
}
