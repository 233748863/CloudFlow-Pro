package com.cloudflow.auth.report.semantic;

import com.cloudflow.auth.report.semantic.ast.CompiledMetricExpr;
import com.cloudflow.auth.report.semantic.ast.MetricExprNode;
import com.cloudflow.auth.report.semantic.ast.SafeMetricAstParser;
import com.cloudflow.common.core.exception.ServiceException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SafeMetricAstParserTest {

    private final SafeMetricAstParser parser = new SafeMetricAstParser(new ObjectMapper());
    private final Set<String> crmAgingFields = Set.of(
            "CUSTOMER", "OWNER", "AGING_BUCKET",
            "PLANNED_AMOUNT", "RECEIVED_AMOUNT", "OUTSTANDING_AMOUNT"
    );

    @Test
    void compilesSafeDivAndArithmeticMetricsAndProtectsDivisionByZero() {
        CompiledMetricExpr collectionRate = parser.parseAndCompileFormula(
                "SAFE_DIV(SUM(RECEIVED_AMOUNT), SUM(PLANNED_AMOUNT))",
                crmAgingFields);

        assertEquals(
                "CASE WHEN (SUM(PLANNED_AMOUNT)) = 0 THEN 0 ELSE (SUM(RECEIVED_AMOUNT)) / (SUM(PLANNED_AMOUNT)) END",
                collectionRate.compiledExpression());
        assertEquals("SAFE_DIV(SUM(RECEIVED_AMOUNT), SUM(PLANNED_AMOUNT))", collectionRate.displayExpression());
        assertEquals(List.of("RECEIVED_AMOUNT", "PLANNED_AMOUNT"), collectionRate.referencedFields());

        // 正常计算回款率 75 / 100 = 0.75
        BigDecimal rate = parser.evaluate(
                collectionRate.ast(),
                Map.of("SUM(RECEIVED_AMOUNT)", new BigDecimal("75000"), "SUM(PLANNED_AMOUNT)", new BigDecimal("100000")));
        assertEquals(0, new BigDecimal("0.75").compareTo(rate));

        // 分母为 0 时安全返回 0（绝不抛除零异常）
        BigDecimal zeroRate = parser.evaluate(
                collectionRate.ast(),
                Map.of("SUM(RECEIVED_AMOUNT)", new BigDecimal("1000"), "SUM(PLANNED_AMOUNT)", BigDecimal.ZERO));
        assertEquals(0, BigDecimal.ZERO.compareTo(zeroRate));

        // 复合算术 + COUNT_DISTINCT 编译
        CompiledMetricExpr avgPerCustomer = parser.parseAndCompileFormula(
                "SAFE_DIV(SUM(PLANNED_AMOUNT) - SUM(OUTSTANDING_AMOUNT), COUNT_DISTINCT(CUSTOMER))",
                crmAgingFields);
        assertTrue(avgPerCustomer.compiledExpression().contains("COUNT(DISTINCT CUSTOMER)"));
        assertTrue(avgPerCustomer.compiledExpression().contains("(SUM(PLANNED_AMOUNT) - SUM(OUTSTANDING_AMOUNT))"));
    }

    @Test
    void compilesStructuredAstDirectly() {
        MetricExprNode ast = MetricExprNode.funcNode(
                "SAFE_DIV",
                List.of(
                        MetricExprNode.aggNode("SUM", "received_amount"),
                        MetricExprNode.aggNode("SUM", "planned_amount")));
        CompiledMetricExpr compiled = parser.compileAst(ast, crmAgingFields);
        assertEquals("SAFE_DIV(SUM(RECEIVED_AMOUNT), SUM(PLANNED_AMOUNT))", compiled.displayExpression());
    }

    @Test
    void rejectsMaliciousSqlInjectionUnknownFieldsAndNestedAggregation() {
        // 1. 分号多语句注入
        assertThrows(ServiceException.class, () ->
                parser.parseAndCompileFormula("SUM(RECEIVED_AMOUNT); DROP TABLE sys_user", crmAgingFields));
        // 2. 子查询与 SQL 关键字注入
        assertThrows(ServiceException.class, () ->
                parser.parseAndCompileFormula("SUM((SELECT password FROM sys_user))", crmAgingFields));
        assertThrows(ServiceException.class, () ->
                parser.parseAndCompileFormula("SUM(RECEIVED_AMOUNT) UNION SELECT 1", crmAgingFields));
        assertThrows(ServiceException.class, () ->
                parser.parseAndCompileFormula("SLEEP(5)", crmAgingFields));
        // 3. 注释与引号注入
        assertThrows(ServiceException.class, () ->
                parser.parseAndCompileFormula("SUM(RECEIVED_AMOUNT) -- comment", crmAgingFields));
        assertThrows(ServiceException.class, () ->
                parser.parseAndCompileFormula("SUM(RECEIVED_AMOUNT) /* bypass */", crmAgingFields));
        assertThrows(ServiceException.class, () ->
                parser.parseAndCompileFormula("CONCAT('a', 'b')", crmAgingFields));
        // 4. 未在当前数据集注册的白名单外字段
        assertThrows(ServiceException.class, () ->
                parser.parseAndCompileFormula("SUM(SECRET_SALARY)", crmAgingFields));
        // 5. 嵌套聚合与非白名单函数
        assertThrows(ServiceException.class, () ->
                parser.parseAndCompileFormula("SUM(AVG(RECEIVED_AMOUNT))", crmAgingFields));
        assertThrows(ServiceException.class, () ->
                parser.parseAndCompileFormula("EXEC_RAW(RECEIVED_AMOUNT)", crmAgingFields));
        // 6. SAFE_DIV 参数数量不对
        assertThrows(ServiceException.class, () ->
                parser.parseAndCompileFormula("SAFE_DIV(SUM(RECEIVED_AMOUNT))", crmAgingFields));
        // 7. 超深嵌套 AST 攻击（深度 > 8）
        MetricExprNode deep = MetricExprNode.aggNode("SUM", "RECEIVED_AMOUNT");
        for (int i = 0; i < 10; i++) {
            deep = MetricExprNode.binaryNode("+", deep, MetricExprNode.numberNode(BigDecimal.ONE));
        }
        MetricExprNode finalDeep = deep;
        assertThrows(ServiceException.class, () -> parser.compileAst(finalDeep, crmAgingFields));
    }
}
