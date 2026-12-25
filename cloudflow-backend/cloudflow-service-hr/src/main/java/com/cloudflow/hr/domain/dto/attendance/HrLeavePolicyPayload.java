package com.cloudflow.hr.domain.dto.attendance;

import lombok.Data;

@Data
public class HrLeavePolicyPayload {
    private Long policyId;
    private String policyCode;
    private String policyName;
    private String description;
    private String status;
    private Integer version;
}
