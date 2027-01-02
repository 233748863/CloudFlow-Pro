package com.cloudflow.auth.automation.client;

import com.cloudflow.common.core.domain.R;
import lombok.Data;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 自动化引擎调用 OA 创建项目的内部 Feign 客户端。
 */
@FeignClient(name = "cloudflow-service-oa", contextId = "autoOaClient")
public interface AutoOaClient {

    @PostMapping("/inner/oa/crm/projects/create")
    R<Long> createProject(
            @RequestHeader("X-Inner-Call") String innerCall,
            @RequestHeader("X-From-Service") String fromService,
            @RequestHeader("X-Tenant-Id") Long tenantId,
            @RequestBody ProjectDraftPayload request);

    @Data
    class ProjectDraftPayload {
        private String projectName;
        private String projectType;
        private Long customerId;
        private String customerName;
        private Long contractId;
        private String contractNo;
        private Long ownerId;
        private String ownerName;
        private LocalDate startDate;
        private LocalDate endDate;
        private BigDecimal budgetAmount;
        private String priority;
        private String status;
        private String sourceType;
        private Long sourceId;
        private String sourceName;
        private String remark;
    }
}
