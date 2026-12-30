package com.cloudflow.workflow.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ApprovalWorkspaceRouteTest {

    private final ApprovalWorkspaceServiceImpl service = new ApprovalWorkspaceServiceImpl(
            null, null, null, null, null, null, null, null);

    @Test
    void resolveRoutePathMatchesFrontendRouterDefinitions() {
        Map<String, String> expectedBaseRoutes = new LinkedHashMap<>();
        expectedBaseRoutes.put("crm_quote", "/office/crm/quotes");
        expectedBaseRoutes.put("crm_opportunity", "/crm/opportunities");
        expectedBaseRoutes.put("crm_refund", "/crm/receivables");
        expectedBaseRoutes.put("crm_lead", "/crm/leads");
        expectedBaseRoutes.put("crm_credit", "/crm/customers");
        expectedBaseRoutes.put("oa_contract", "/office/contracts");
        expectedBaseRoutes.put("oa_trip", "/office/business-trip");
        expectedBaseRoutes.put("oa_expense", "/expense/claim");
        expectedBaseRoutes.put("oa_payment", "/payment/request");
        expectedBaseRoutes.put("oa_budget", "/office/budget");
        expectedBaseRoutes.put("oa_rfq", "/office/rfqs");
        expectedBaseRoutes.put("oa_purchase", "/office/purchase-request");
        expectedBaseRoutes.put("oa_timesheet", "/office/project/timesheets");
        expectedBaseRoutes.put("oa_project", "/office/project");
        expectedBaseRoutes.put("oa_meeting", "/meeting-room");
        expectedBaseRoutes.put("oa_seal", "/admin/seal");
        expectedBaseRoutes.put("oa_vehicle", "/admin/vehicle/list");
        expectedBaseRoutes.put("oa_asset", "/admin/asset");
        expectedBaseRoutes.put("oa_consumable", "/admin/consumable");
        expectedBaseRoutes.put("hr_settlement", "/hr/final-settlements");
        expectedBaseRoutes.put("hr_onboard", "/hr/lifecycle");
        expectedBaseRoutes.put("hr_leave", "/hr/attendance");
        expectedBaseRoutes.put("hr_advance", "/hr/advances");
        expectedBaseRoutes.put("hr_benefit", "/hr/benefits");
        expectedBaseRoutes.put("hr_payroll", "/hr/payroll");
        expectedBaseRoutes.put("hr_offer", "/hr/recruitment");
        expectedBaseRoutes.put("hr_appraisal", "/hr/performance");
        expectedBaseRoutes.put("hr_training", "/hr/training");
        expectedBaseRoutes.put("hr_grievance", "/hr/relations");
        expectedBaseRoutes.put("hr_employee", "/hr/employees");

        for (Map.Entry<String, String> entry : expectedBaseRoutes.entrySet()) {
            String key = entry.getKey() + ":1001";
            assertEquals(entry.getValue() + "?bizId=1001",
                    service.resolveRoutePath(entry.getKey(), key),
                    "Prefix mismatch: " + entry.getKey());
        }
        assertNull(service.resolveRoutePath(null, "unknown:1"));
        assertEquals("/office/budget", service.resolveRoutePath("oa_budget", "oa_budget"));
    }
}
