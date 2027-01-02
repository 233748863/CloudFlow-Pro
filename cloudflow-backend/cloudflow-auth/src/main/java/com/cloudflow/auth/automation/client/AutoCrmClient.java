package com.cloudflow.auth.automation.client;

import com.cloudflow.common.core.domain.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * 自动化引擎调用 CRM 创建跟进任务的内部 Feign 客户端。
 */
@FeignClient(name = "cloudflow-service-crm", contextId = "autoCrmClient")
public interface AutoCrmClient {

    @PostMapping("/inner/crm/automation/activities")
    R<Long> createActivity(
            @RequestHeader("X-Inner-Call") String innerCall,
            @RequestHeader("X-From-Service") String fromService,
            @RequestHeader("X-Tenant-Id") Long tenantId,
            @RequestBody AutomationActivityPayload request);

    record AutomationActivityPayload(
            Long tenantId,
            Long customerId,
            String customerName,
            String subject,
            String description,
            Long ownerId,
            String ownerName) {
    }
}
