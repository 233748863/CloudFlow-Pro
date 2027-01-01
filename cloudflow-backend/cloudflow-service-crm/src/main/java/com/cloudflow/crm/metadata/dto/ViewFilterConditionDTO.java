package com.cloudflow.crm.metadata.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 视图与自定义字段查询单条白名单过滤条件入参。
 */
@Data
public class ViewFilterConditionDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotBlank(message = "筛选字段标识不能为空")
    private String fieldKey;

    /** 字段来源：CUSTOM（自定义字段）或 STANDARD（标准字段），默认 CUSTOM */
    private String source;

    /** 白名单操作符：EQ/NEQ/CONTAINS/GT/GTE/LT/LTE/IN/IS_EMPTY */
    @NotBlank(message = "筛选操作符不能为空")
    private String operator;

    private String value;

    private List<String> values;
}
