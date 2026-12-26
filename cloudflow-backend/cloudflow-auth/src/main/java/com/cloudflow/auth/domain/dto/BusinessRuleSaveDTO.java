package com.cloudflow.auth.domain.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 业务规则保存/草稿入参。
 */
@Data
public class BusinessRuleSaveDTO {
    private Long id;
    @NotBlank(message = "规则编码不能为空")
    private String ruleCode;
    private String ruleName;
    private String module;
    private BigDecimal thresholdValue;
    private String effect;
    private Integer enabled;
    private Integer priority;
    private String remark;
    private String conditionExpression;
}
