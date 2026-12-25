package com.cloudflow.hr.domain.dto.attendance;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class HrLeavePolicyDetailPayload {
    private Long detailId;
    private Long policyId;
    private Long leaveTypeId;
    private BigDecimal annualDays;
}
