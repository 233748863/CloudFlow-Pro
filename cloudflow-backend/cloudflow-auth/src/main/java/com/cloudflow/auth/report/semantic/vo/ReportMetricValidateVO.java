package com.cloudflow.auth.report.semantic.vo;

import com.cloudflow.auth.report.semantic.ast.MetricExprNode;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 计算指标在线安全校验与编译预览回执。
 */
@Data
public class ReportMetricValidateVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Boolean valid;
    private MetricExprNode exprAst;
    private String exprDisplay;
    private String compiledExpression;
    private List<String> referencedFields;
    private String errorMessage;
}
