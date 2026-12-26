package com.cloudflow.auth.domain.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 跨服务统一业务规则评估请求入参。
 */
@Data
public class RuleEvaluateRequestDTO {
    @NotBlank(message = "模块标识不能为空")
    private String module;
    @NotBlank(message = "规则编码不能为空")
    private String ruleCode;
    private String businessType;
    private Long businessId;
    private BigDecimal actualValue;
    private Map<String, Object> context;
    private Boolean recordHit;
}
