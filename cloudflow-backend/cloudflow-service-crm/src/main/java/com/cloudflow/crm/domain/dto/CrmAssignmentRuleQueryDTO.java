package com.cloudflow.crm.domain.dto;

import lombok.Data;

@Data
public class CrmAssignmentRuleQueryDTO {
    private String ruleName;
    private String ruleType;
    private String targetType;
    private String status;
    private Long deptId;
}
