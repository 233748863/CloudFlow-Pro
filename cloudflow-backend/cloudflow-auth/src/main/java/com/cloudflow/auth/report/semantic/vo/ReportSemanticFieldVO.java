package com.cloudflow.auth.report.semantic.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * BI 语义层字段元数据展示视图。
 */
@Data
public class ReportSemanticFieldVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long fieldId;
    private String datasetCode;
    private String columnCode;
    private String displayName;
    private String physicalType;
    private Boolean dimension;
    private List<String> allowedAggregates;
    private String semanticType;
    private String dictType;
    private String formatPattern;
    private List<String> timeGrains;
    private String businessDefinition;
    private Boolean filterable;
    private Boolean drillable;
    private Integer sortNo;
}
