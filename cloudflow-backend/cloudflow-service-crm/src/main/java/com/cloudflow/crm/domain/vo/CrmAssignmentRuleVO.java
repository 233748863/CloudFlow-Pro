package com.cloudflow.crm.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class CrmAssignmentRuleVO {
    private Long ruleId;
    private String ruleName;
    private String ruleType;
    private String targetType;
    private Integer priority;
    private String status;
    private Integer enabledFlag;
    private Integer inactiveDays;
    private Integer maxPerOwner;
    private Long deptId;
    private String deptName;
    private String customerLevel;
    private String customerTags;
    private String assignStrategy;
    private String assignMode;
    private Long territoryId;
    private String industry;
    private String matchIndustry;
    private String source;
    private String matchSource;
    private String candidateUserIds;
    private String assigneeUserIds;
    private Long lastAssignedUserId;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate effectiveStart;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate effectiveEnd;
    private String remark;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
