package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class HrLeaveQuotaPayload {

    private Long id;

    private Long tenantId;
    private Long employeeId;
    private Long leaveTypeId;
    private Long periodId;
    private BigDecimal totalQuota;
    private BigDecimal usedQuota;
    private BigDecimal frozenQuota;
    private BigDecimal availableQuota;
    private LocalDate expiryDate;
    private LocalDateTime lastCalcTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
