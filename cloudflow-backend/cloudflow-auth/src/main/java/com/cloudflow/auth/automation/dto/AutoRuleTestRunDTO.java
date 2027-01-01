package com.cloudflow.auth.automation.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 自动化规则试跑测试入参。
 */
@Data
public class AutoRuleTestRunDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    @Size(max = 16384, message = "测试载荷 JSON 不能超过16KB")
    private String payloadJson;

    @Size(max = 64, message = "追踪 ID 不能超过64个字符")
    private String traceId;

    @Min(value = 0, message = "级联深度不能为负数")
    @Max(value = 20, message = "级联深度不能超过20")
    private Integer cascadeDepth;

    private List<Long> visitedRuleIds;
}
