package com.cloudflow.auth.domain.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 业务规则命中记录上报入参。
 */
@Data
public class BusinessRuleHitRecordCreateDTO {
    @NotBlank(message = "规则编码不能为空")
    private String ruleCode;
    private String businessType;
    private Long businessId;
    private BigDecimal thresholdValue;
    private BigDecimal actualValue;
    private String effect;
    private String hitResult;
}
