package com.cloudflow.crm.metadata.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 单条业务记录的单个自定义字段值强类型返回 VO。
 */
@Data
public class CustomFieldValueItemVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long fieldId;

    private String fieldKey;

    private String fieldLabel;

    private String fieldType;

    private String textValue;

    private BigDecimal numberValue;

    private Boolean boolValue;

    private Long userRefId;

    private String userRefName;

    private List<String> multiValues;

    /** 面向表格与详情页直接展示的格式化文本 */
    private String displayValue;
}
