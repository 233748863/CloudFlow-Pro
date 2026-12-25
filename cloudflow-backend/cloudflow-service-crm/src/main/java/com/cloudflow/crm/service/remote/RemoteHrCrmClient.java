package com.cloudflow.crm.service.remote;

import com.cloudflow.common.core.domain.R;
import lombok.Data;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@FeignClient(
        name = "cloudflow-service-hr",
        contextId = "crmRemoteHrCrmClient",
        path = "/inner/hr/crm"
)
public interface RemoteHrCrmClient {

    @GetMapping("/payroll-periods")
    R<List<PayrollPeriodVO>> listPayrollPeriods(@RequestParam(value = "status", required = false) String status);

    @GetMapping("/comp-components")
    R<List<CompComponentVO>> listCompComponents(@RequestParam(value = "status", required = false) String status,
                                                @RequestParam(value = "componentType", required = false) String componentType,
                                                @RequestParam(value = "taxable", required = false) Integer taxable);

    @PostMapping("/comp-changes/by-ids")
    R<List<CompChangeVO>> listCompChangesByIds(@RequestBody List<Long> compChangeIds);

    @GetMapping("/employees/active-owners")
    R<List<ActiveOwnerVO>> listActiveOwners();

    @Data
    class PayrollPeriodVO {
        private Long periodId;
        private String periodCode;
        private String periodName;
        private LocalDate startDate;
        private LocalDate endDate;
        private String status;
    }

    @Data
    class CompComponentVO {
        private Long componentId;
        private String componentCode;
        private String componentName;
        private String componentType;
        private Integer taxable;
        private String status;
    }

    @Data
    class CompChangeVO {
        private Long changeId;
        private Long employeeId;
        private String sourceBizType;
        private Long sourceBizId;
        private Long payrollPeriodId;
        private String payrollPeriodName;
        private Long salaryComponentId;
        private BigDecimal changeAmount;
        private String status;
        private Integer deleted;
        private String payrollState;
        private String auditJson;
        private LocalDateTime updateTime;
    }

    @Data
    class ActiveOwnerVO {
        private Long userId;
        private Long employeeId;
        private String employeeNo;
        private String employeeName;
        private Long deptId;
        private String deptName;
    }
}
