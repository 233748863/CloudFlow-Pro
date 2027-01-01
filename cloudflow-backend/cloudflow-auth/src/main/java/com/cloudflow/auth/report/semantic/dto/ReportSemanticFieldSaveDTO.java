package com.cloudflow.auth.report.semantic.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * BI 语义层字段元数据保存项。
 */
@Data
public class ReportSemanticFieldSaveDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "字段编码不能为空")
    @Size(max = 64, message = "字段编码不能超过64个字符")
    private String columnCode;

    @NotBlank(message = "业务显示名不能为空")
    @Size(max = 128, message = "业务显示名不能超过128个字符")
    private String displayName;

    /** DIMENSION / TIME / MEASURE_RAW / ORG_DEPT / ORG_USER / DICT */
    @NotBlank(message = "语义类型不能为空")
    private String semanticType;

    @Size(max = 64, message = "字典编码不能超过64个字符")
    private String dictType;

    /** NONE / CURRENCY_CNY / PERCENT_2 / INTEGER / HOURS / NUMBER_2 */
    private String formatPattern;

    private List<String> timeGrains;

    @Size(max = 500, message = "业务口径说明不能超过500个字符")
    private String businessDefinition;

    private Boolean filterable;
    private Boolean drillable;
    private Integer sortNo;
}
