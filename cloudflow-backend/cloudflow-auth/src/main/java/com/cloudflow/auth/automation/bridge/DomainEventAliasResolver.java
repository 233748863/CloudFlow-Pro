package com.cloudflow.auth.automation.bridge;

import java.util.Locale;
import java.util.Map;

/**
 * 历史大写 Outbox 事件名到平台标准领域事件目录（sys_domain_event_catalog）的规范化映射。
 */
public final class DomainEventAliasResolver {

    private static final Map<String, String> LEGACY_TO_CANONICAL = Map.ofEntries(
            Map.entry("CONTRACT_CREATED", "oa.contract.created"),
            Map.entry("CONTRACT_APPROVED", "oa.contract.approved"),
            Map.entry("CONTRACT_SIGNED", "oa.contract.signed"),
            Map.entry("EXPENSE_CLAIM_PAID", "oa.expense.paid"),
            Map.entry("EXPENSE_CLAIM_APPROVED", "oa.expense.approved"),
            Map.entry("PURCHASE_REQUEST_APPROVED", "oa.purchase.approved"),
            Map.entry("PAYMENT_REQUEST_PAID", "oa.payment.paid"),
            Map.entry("CRM_LEAD_CREATED", "crm.lead.created"),
            Map.entry("CRM_LEAD_CONVERTED", "crm.lead.converted"),
            Map.entry("CRM_CUSTOMER_CREATED", "crm.customer.created"),
            Map.entry("CRM_CUSTOMER_OWNER_CHANGED", "crm.customer.owner_changed"),
            Map.entry("CRM_OPPORTUNITY_WON", "crm.opportunity.won"),
            Map.entry("CRM_OPPORTUNITY_LOST", "crm.opportunity.lost"),
            Map.entry("CRM_QUOTE_SUBMITTED", "crm.quote.submitted"),
            Map.entry("CRM_QUOTE_APPROVED", "crm.quote.approved"),
            Map.entry("CRM_RECEIVABLE_RECEIVED", "crm.receivable.received"),
            Map.entry("CRM_TICKET_CREATED", "crm.ticket.created"),
            Map.entry("CRM_TICKET_RESOLVED", "crm.ticket.resolved"),
            Map.entry("HR_EMPLOYEE_ONBOARDED", "hr.employee.onboarded"),
            Map.entry("HR_EMPLOYEE_OFFBOARDED", "hr.employee.offboarded"),
            Map.entry("HR_PAYROLL_PAID", "hr.payroll.paid"),
            Map.entry("HR_LEAVE_APPROVED", "hr.leave.approved"),
            Map.entry("WORKFLOW_APPROVED", "wf.instance.approved"),
            Map.entry("WORKFLOW_REJECTED", "wf.instance.rejected")
    );

    private DomainEventAliasResolver() {
    }

    public static String resolveCanonical(String rawEventType) {
        if (rawEventType == null || rawEventType.isBlank()) {
            return "";
        }
        String trimmed = rawEventType.trim();
        if (trimmed.contains(".")) {
            return trimmed.toLowerCase(Locale.ROOT);
        }
        return LEGACY_TO_CANONICAL.getOrDefault(trimmed.toUpperCase(Locale.ROOT), trimmed);
    }
}
