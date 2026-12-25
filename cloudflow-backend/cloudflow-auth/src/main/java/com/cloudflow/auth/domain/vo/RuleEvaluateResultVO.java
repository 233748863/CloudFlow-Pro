package com.cloudflow.auth.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 跨服务统一业务规则评估结果视图。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RuleEvaluateResultVO {
    private Boolean matched;
    private Boolean blocked;
    private Boolean warning;
    private String module;
    private String ruleCode;
    private String ruleName;
    private BigDecimal thresholdValue;
    private BigDecimal actualValue;
    private String effect;
    private String message;
}
