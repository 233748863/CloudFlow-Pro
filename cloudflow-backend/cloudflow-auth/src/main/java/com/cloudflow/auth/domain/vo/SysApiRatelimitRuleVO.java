package com.cloudflow.auth.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class SysApiRatelimitRuleVO {
    private Long id;
    private Long tenantId;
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
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
