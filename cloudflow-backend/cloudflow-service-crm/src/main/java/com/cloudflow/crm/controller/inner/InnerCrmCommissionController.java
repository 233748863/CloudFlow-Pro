package com.cloudflow.crm.controller.inner;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.event.commission.CommissionEvents;
import com.cloudflow.common.event.outbox.OutboxEvent;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.crm.mapper.InnerCrmCommissionMapper;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * CRM 内部提成事件查询接口，供 HR 提成核算服务调用，消除 HR 跨库直查 crm_deal_allocation / crm_deal_event。
 */
@RestController
@RequestMapping("/inner/crm/commission")
@RequiredArgsConstructor
public class InnerCrmCommissionController {

    private final InnerCrmCommissionMapper commissionMapper;

    @Inner(allowedServices = "cloudflow-service-hr")
    @GetMapping("/allocation/{allocationId}")
    public R<CommissionEvents.Fact> getSource(@PathVariable("allocationId") Long allocationId,
                                              @RequestParam(value = "tenantId", required = false) Long tenantId) {
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(commissionMapper.selectCommissionSource(resolvedTenant, allocationId));
    }

    @Inner(allowedServices = "cloudflow-service-hr")
    @GetMapping("/allocation/{allocationId}/refunds")
    public R<List<Long>> getRefunds(@PathVariable("allocationId") Long allocationId,
                                    @RequestParam(value = "tenantId", required = false) Long tenantId) {
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(commissionMapper.selectCommissionRefunds(resolvedTenant, allocationId));
    }

    @Inner(allowedServices = "cloudflow-service-hr")
    @GetMapping("/requests/by-employee")
    public R<List<OutboxEvent>> getRequestsByEmployee(@RequestParam(value = "tenantId", required = false) Long tenantId,
                                                      @RequestParam("employeeId") Long employeeId) {
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(commissionMapper.selectCommissionRequestsByEmployee(resolvedTenant, employeeId));
    }

    @Inner(allowedServices = "cloudflow-service-hr")
    @GetMapping("/requests/by-allocation")
    public R<List<OutboxEvent>> getRequestsByAllocation(@RequestParam(value = "tenantId", required = false) Long tenantId,
                                                        @RequestParam("aggregateType") String aggregateType,
                                                        @RequestParam("aggregateId") Long aggregateId,
                                                        @RequestParam("eventType") String eventType) {
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(commissionMapper.selectCommissionRequestsByAllocation(resolvedTenant, aggregateType, aggregateId, eventType));
    }
}
