package com.cloudflow.auth.report.semantic.ast;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * BI 受控计算指标 AST 强类型节点（零自由 SQL）。
 * 节点类型 nodeType：AGG / FUNC / BINARY / FIELD / NUMBER。
 */
@Data
public class MetricExprNode implements Serializable {
    private static final long serialVersionUID = 1L;

    /** 节点类型：AGG / FUNC / BINARY / FIELD / NUMBER */
    private String nodeType;

    /** 聚合函数(SUM/AVG/COUNT/COUNT_DISTINCT/MAX/MIN) 或 安全函数(SAFE_DIV) */
    private String func;

    /** 二元运算符(+ / - / * / /) */
    private String op;

    /** 白名单字段编码 */
    private String field;

    /** 数值字面量（严禁字符串字面量） */
    private BigDecimal numberValue;

    /** 二元运算左操作数 */
    private MetricExprNode left;

    /** 二元运算右操作数 */
    private MetricExprNode right;

    /** 函数参数列表 */
    private List<MetricExprNode> args;

    public static MetricExprNode fieldNode(String fieldCode) {
        MetricExprNode node = new MetricExprNode();
        node.setNodeType("FIELD");
        node.setField(fieldCode);
        return node;
    }

    public static MetricExprNode numberNode(BigDecimal value) {
        MetricExprNode node = new MetricExprNode();
        node.setNodeType("NUMBER");
        node.setNumberValue(value);
        return node;
    }

    public static MetricExprNode aggNode(String funcName, String fieldCode) {
        MetricExprNode node = new MetricExprNode();
        node.setNodeType("AGG");
        node.setFunc(funcName);
        node.setField(fieldCode);
        return node;
    }

    public static MetricExprNode funcNode(String funcName, List<MetricExprNode> args) {
        MetricExprNode node = new MetricExprNode();
        node.setNodeType("FUNC");
        node.setFunc(funcName);
        node.setArgs(args);
        return node;
    }

    public static MetricExprNode binaryNode(String operator, MetricExprNode left, MetricExprNode right) {
        MetricExprNode node = new MetricExprNode();
        node.setNodeType("BINARY");
        node.setOp(operator);
        node.setLeft(left);
        node.setRight(right);
        return node;
    }
}
