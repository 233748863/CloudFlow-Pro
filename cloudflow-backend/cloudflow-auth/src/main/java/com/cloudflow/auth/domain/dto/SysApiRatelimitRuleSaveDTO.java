package com.cloudflow.auth.domain.dto;

import lombok.Data;

@Data
public class SysApiRatelimitRuleSaveDTO {
    private Long id;
    private String ruleCode;
    private String ruleName;
    private String serviceName;
    private String pathPattern;
    private String httpMethod;
    private String dimension;
    private Integer rps;
    private Integer burst;
    private Integer windowSeconds;
    private String status;
    private Integer priority;
    private String rejectStrategy;
    private String remark;
    private Integer version;
}
