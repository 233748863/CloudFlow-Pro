package com.cloudflow.crm.metadata.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 单条业务记录的单个自定义字段值强类型入参。
 */
@Data
public class CustomFieldValueItemDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotBlank(message = "字段编码不能为空")
    private String fieldKey;

    private String textValue;

    private BigDecimal numberValue;

    private Boolean boolValue;

    private Long userRefId;

    private String userRefName;

    private List<String> multiValues;
}
