package com.cloudflow.auth.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 业务规则命中记录视图对象。
 */
@Data
public class BusinessRuleHitRecordVO {
    private Long id;
    private String ruleCode;
    private String businessType;
    private Long businessId;
    private BigDecimal thresholdValue;
    private BigDecimal actualValue;
    private String effect;
    private String hitResult;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdTime;
}
