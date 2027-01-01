package com.cloudflow.auth.automation.vo;

import com.cloudflow.auth.automation.dto.AutoConditionItemDTO;
import com.cloudflow.auth.automation.dto.AutoFlowStepDTO;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 无代码事件自动化规则脱敏视图。
 */
@Data
public class AutoRuleVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long ruleId;
    private String ruleCode;
    private String ruleName;
    private String description;
    private String triggerType;
    private String triggerEventType;
    private String cronExpression;
    private List<AutoConditionItemDTO> triggerConditions;
    private String inboundUrl;
    private String inboundSecretMasked;
    private List<AutoFlowStepDTO> steps;
    private Integer maxRunsPerMinute;
    private String status;
    private Long runCount;
    private Long failCount;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastRunTime;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
