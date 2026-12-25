package com.cloudflow.crm.domain.dto;

import lombok.Data;

@Data
public class CrmLeadScoreRuleDTO {
    private Long ruleId;
    private String ruleName;
    private String fieldName;
    private String operator;
    private String fieldValue;
    private String matchValue;
    private Integer score;
    private Integer scoreDelta;
    private Integer enabledFlag;
    private Integer sortNo;
    private Integer version;
}
