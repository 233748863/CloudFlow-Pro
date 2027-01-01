package com.cloudflow.auth.automation.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 跨模块无代码事件自动化规则保存入参。
 */
@Data
public class AutoRuleSaveDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "规则编码不能为空")
    @Size(max = 64, message = "规则编码不能超过64个字符")
    @Pattern(regexp = "^[A-Za-z][A-Za-z0-9_-]{1,63}$", message = "规则编码须以字母开头，仅含字母数字下划线或连字符")
    private String ruleCode;

    @NotBlank(message = "规则名称不能为空")
    @Size(max = 128, message = "规则名称不能超过128个字符")
    private String ruleName;

    @Size(max = 500, message = "规则说明不能超过500个字符")
    private String description;

    /** DOMAIN_EVENT / SCHEDULE_CRON / INBOUND_WEBHOOK */
    @NotBlank(message = "触发类型不能为空")
    private String triggerType;

    /** 当 triggerType=DOMAIN_EVENT 时必填 */
    @Size(max = 96, message = "领域事件编码不能超过96个字符")
    private String triggerEventType;

    /** 当 triggerType=SCHEDULE_CRON 时必填 */
    @Size(max = 64, message = "Cron 表达式不能超过64个字符")
    private String cronExpression;

    /** 触发器前置字段变更条件（可选） */
    @Valid
    private List<AutoConditionItemDTO> triggerConditions;

    /** 编排步骤列表（至少 1 个步骤） */
    @Valid
    @NotEmpty(message = "请至少编排一个执行步骤")
    private List<AutoFlowStepDTO> steps;

    @Min(value = 1, message = "每分钟上限最小为1")
    @Max(value = 300, message = "单规则每分钟上限最大为300")
    private Integer maxRunsPerMinute;

    private Integer version;
}
