package com.cloudflow.auth.report.semantic.ast;

import java.util.List;

/**
 * 经过白名单 AST 安全校验和编译后的 BI 计算指标产物。
 */
public record CompiledMetricExpr(
        MetricExprNode ast,
        String compiledExpression,
        String displayExpression,
        List<String> referencedFields,
        String canonicalAstJson) {
}
