package com.cloudflow.hr.client;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.event.commission.CommissionEvents;
import com.cloudflow.common.event.outbox.OutboxEvent;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "cloudflow-service-crm", path = "/inner/crm/commission", contextId = "hrCrmCommissionClient")
public interface HrCrmCommissionClient {

    @GetMapping("/allocation/{allocationId}")
    R<CommissionEvents.Fact> getSource(@PathVariable("allocationId") Long allocationId,
                                       @RequestParam("tenantId") Long tenantId);

    @GetMapping("/allocation/{allocationId}/refunds")
    R<List<Long>> getRefunds(@PathVariable("allocationId") Long allocationId,
                             @RequestParam("tenantId") Long tenantId);

    @GetMapping("/requests/by-employee")
    R<List<OutboxEvent>> getRequestsByEmployee(@RequestParam("tenantId") Long tenantId,
                                               @RequestParam("employeeId") Long employeeId);

    @GetMapping("/requests/by-allocation")
    R<List<OutboxEvent>> getRequestsByAllocation(@RequestParam("tenantId") Long tenantId,
                                                 @RequestParam("aggregateType") String aggregateType,
                                                 @RequestParam("aggregateId") Long aggregateId,
                                                 @RequestParam("eventType") String eventType);
}
