package com.cloudflow.auth.report.semantic.dto;

import com.cloudflow.auth.report.semantic.ast.MetricExprNode;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 在线安全公式校验与 AST 编译预览入参。
 */
@Data
public class ReportMetricValidateDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    @Size(max = 500, message = "公式文本不能超过500个字符")
    private String formula;

    private MetricExprNode exprAst;
}
