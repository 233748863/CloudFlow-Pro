package com.cloudflow.crm.metadata.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 内部 MyBatis XML 参数化索引列过滤条件对象（绝不直接拼接列名或操作符）。
 */
@Data
public class CustomFieldIndexFilterParam implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long fieldId;

    /** 强类型目标索引列标识：STR / NUM / DATE / BOOL / JSON */
    private String valueColumn;

    /** 白名单操作符：EQ / NEQ / CONTAINS / GT / GTE / LT / LTE / IN / IS_EMPTY */
    private String operator;

    private String strValue;

    private BigDecimal numValue;

    private LocalDateTime dateValue;

    private LocalDateTime dateEndValue;

    private Integer boolValue;

    private List<String> strValues;

    private List<BigDecimal> numValues;

    /** 是否为多选枚举 JSON 数组字段 */
    private boolean multiSelect;
}
