package com.cloudflow.auth.report.semantic.vo;

import com.cloudflow.auth.report.semantic.ast.MetricExprNode;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * BI 受控计算指标展示视图。
 */
@Data
public class ReportMetricVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long metricId;
    private String datasetCode;
    private String metricCode;
    private String metricName;
    private MetricExprNode exprAst;
    private String exprDisplay;
    private String compiledExpression;
    private List<String> referencedFields;
    private String formatPattern;
    private Boolean supportYoyMom;
    private String businessDefinition;
    private String status;
    private Integer version;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
