package com.cloudflow.auth.automation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 自动化条件判断项（白名单操作符：EQ/NEQ/GT/GTE/LT/LTE/IN/CONTAINS/CHANGED_TO）。
 */
@Data
public class AutoConditionItemDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "条件字段路径不能为空")
    @Size(max = 128, message = "条件字段路径不能超过128个字符")
    private String field;

    @NotBlank(message = "条件操作符不能为空")
    private String operator;

    @Size(max = 500, message = "条件期望值不能超过500个字符")
    private String value;

    /** 用于 CHANGED_TO 场景可选指定变更前原值 */
    @Size(max = 500, message = "变更前原值不能超过500个字符")
    private String fromValue;
}
