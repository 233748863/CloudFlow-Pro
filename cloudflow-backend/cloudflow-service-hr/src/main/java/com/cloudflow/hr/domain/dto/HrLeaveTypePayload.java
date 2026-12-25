package com.cloudflow.hr.domain.dto;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class HrLeaveTypePayload {

    private Long id;

    private Long tenantId;
    private String leaveCode;
    private String leaveName;
    private Integer needQuota;
    private Integer isPaid;
    private String unit;
    private BigDecimal maxDaysPerYear;
    private Integer applicableAfterDays;
    private BigDecimal maxContinuousDays;
    private Integer carryForwardFlag;
    private BigDecimal maxCarryForwardDays;
    private Integer carryForwardExpireDays;
    private Integer earnedLeaveFlag;
    private String earnedLeaveFrequency;
    private String roundingMode;
    private Integer encashmentFlag;
    private Long encashmentComponentId;
    private Integer lwpFlag;
    private Integer partialPaidFlag;
    private BigDecimal salaryFractionPerDay;
    private Integer compensatoryFlag;
    private Integer optionalLeaveFlag;
    private Integer includeHolidayFlag;
    private Integer allowNegativeFlag;
    private Integer allowOverAllocationFlag;
    private Integer needAttachmentFlag;
    private Integer status;
    private LocalDateTime createTime;
    private Integer version;
    private LocalDateTime updateTime;

    private JsonNode quotaRule;
}
