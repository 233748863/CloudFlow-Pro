package com.cloudflow.workflow.engine.expression;

import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.ConditionGroup;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.ConditionRule;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * 零回溯安全条件与表达式求值器（驱动网关 DMN 决策表、跨字段校验与模板变量替换）。
 */
@Component
public class SafeExpressionEvaluator {

    private static final Pattern TEMPLATE_TOKEN = Pattern.compile("\\{\\{\\s*([A-Za-z0-9_.]+)\\s*\\}\\}");
    private static final Pattern SIMPLE_CMP = Pattern.compile(
            "^\\s*([A-Za-z0-9_.]+)\\s*(==|!=|>=|<=|>|<)\\s*(.+?)\\s*$");

    public boolean evaluateConditionGroup(ConditionGroup group, Map<String, Object> context) {
        if (group == null || group.getRules() == null || group.getRules().isEmpty()) {
            return true;
        }
        boolean isOr = "OR".equalsIgnoreCase(group.getLogic());
        for (ConditionRule rule : group.getRules()) {
            boolean matched = evaluateRule(rule, context);
            if (isOr && matched) {
                return true;
            }
            if (!isOr && !matched) {
                return false;
            }
        }
        return !isOr;
    }

    public boolean evaluateRule(ConditionRule rule, Map<String, Object> context) {
        if (rule == null || rule.getField() == null || rule.getField().isBlank()) {
            return true;
        }
        Object actual = resolvePath(context, rule.getField());
        Object expected = rule.getValue();
        String op = rule.getOperator() == null ? "EQ" : rule.getOperator().trim().toUpperCase(Locale.ROOT);
        return switch (op) {
            case "EQ", "==" -> equalsSmart(actual, expected);
            case "NE", "NEQ", "!=" -> !equalsSmart(actual, expected);
            case "GT", ">" -> compareNumericOrString(actual, expected) > 0;
            case "GTE", ">=" -> compareNumericOrString(actual, expected) >= 0;
            case "LT", "<" -> compareNumericOrString(actual, expected) < 0;
            case "LTE", "<=" -> compareNumericOrString(actual, expected) <= 0;
            case "CONTAINS" -> containsValue(actual, expected);
            case "NOT_CONTAINS" -> !containsValue(actual, expected);
            case "IN" -> inCollection(actual, expected);
            case "NOT_IN" -> !inCollection(actual, expected);
            case "IS_EMPTY", "EMPTY" -> isEmpty(actual);
            case "IS_NOT_EMPTY", "NOT_EMPTY" -> !isEmpty(actual);
            default -> false;
        };
    }

    /**
     * 安全布尔表达式求值（支持 && / || / == / != / >= / <= / > / < 与 null 判空，无代码注入风险）。
     */
    public boolean evaluateBooleanExpr(String expr, Map<String, Object> context) {
        if (expr == null || expr.isBlank()) {
            return true;
        }
        String trimmed = expr.trim();
        if (trimmed.contains("||")) {
            String[] parts = trimmed.split("\\|\\|");
            for (String part : parts) {
                if (evaluateBooleanExpr(part, context)) {
                    return true;
                }
            }
            return false;
        }
        if (trimmed.contains("&&")) {
            String[] parts = trimmed.split("&&");
            for (String part : parts) {
                if (!evaluateBooleanExpr(part, context)) {
                    return false;
                }
            }
            return true;
        }
        Matcher matcher = SIMPLE_CMP.matcher(trimmed);
        if (!matcher.matches()) {
            Object val = resolvePath(context, trimmed);
            if (val instanceof Boolean b) {
                return b;
            }
            return "true".equalsIgnoreCase(String.valueOf(val));
        }
        String leftPath = matcher.group(1);
        String operator = matcher.group(2);
        String rightToken = matcher.group(3).trim();

        Object leftVal = resolvePath(context, leftPath);
        Object rightVal = parseRightToken(rightToken, context);
        ConditionRule rule = new ConditionRule();
        rule.setField(leftPath);
        rule.setOperator(operator);
        rule.setValue(rightVal);
        return switch (operator) {
            case "==" -> equalsSmart(leftVal, rightVal);
            case "!=" -> !equalsSmart(leftVal, rightVal);
            case ">" -> compareNumericOrString(leftVal, rightVal) > 0;
            case ">=" -> compareNumericOrString(leftVal, rightVal) >= 0;
            case "<" -> compareNumericOrString(leftVal, rightVal) < 0;
            case "<=" -> compareNumericOrString(leftVal, rightVal) <= 0;
            default -> false;
        };
    }

    /**
     * 安全渲染 {{form.xxx}} / {{process.title}} / {{starter.name}} 模板变量。
     */
    public String renderTemplate(String template, Map<String, Object> context) {
        if (template == null || template.isEmpty()) {
            return "";
        }
        Matcher matcher = TEMPLATE_TOKEN.matcher(template);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            Object val = resolvePath(context, matcher.group(1));
            String replacement = val == null ? "" : String.valueOf(val);
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    public Object resolvePath(Map<String, Object> context, String path) {
        if (context == null || path == null || path.isBlank()) {
            return null;
        }
        if (context.containsKey(path)) {
            return context.get(path);
        }
        String[] segments = path.split("\\.");
        Object cursor = context;
        for (int i = 0; i < segments.length; i++) {
            String seg = segments[i];
            if (cursor instanceof Map<?, ?> map) {
                if (map.containsKey(seg)) {
                    cursor = map.get(seg);
                } else if (i == 0 && "form".equals(seg)) {
                    Object formObj = map.get("form");
                    cursor = formObj != null ? formObj : map;
                } else {
                    return null;
                }
            } else {
                return null;
            }
        }
        return cursor;
    }

    private Object parseRightToken(String token, Map<String, Object> context) {
        if ("null".equalsIgnoreCase(token)) {
            return null;
        }
        if ("true".equalsIgnoreCase(token)) {
            return Boolean.TRUE;
        }
        if ("false".equalsIgnoreCase(token)) {
            return Boolean.FALSE;
        }
        if ((token.startsWith("'") && token.endsWith("'")) || (token.startsWith("\"") && token.endsWith("\""))) {
            return token.substring(1, token.length() - 1);
        }
        try {
            return new BigDecimal(token);
        } catch (NumberFormatException ignored) {
            return resolvePath(context, token);
        }
    }

    private boolean equalsSmart(Object a, Object b) {
        if (a == null && b == null) {
            return true;
        }
        if (a == null || b == null) {
            return false;
        }
        BigDecimal numA = toDecimal(a);
        BigDecimal numB = toDecimal(b);
        if (numA != null && numB != null) {
            return numA.compareTo(numB) == 0;
        }
        return Objects.equals(String.valueOf(a).trim(), String.valueOf(b).trim());
    }

    private int compareNumericOrString(Object a, Object b) {
        if (a == null && b == null) {
            return 0;
        }
        if (a == null) {
            return -1;
        }
        if (b == null) {
            return 1;
        }
        BigDecimal numA = toDecimal(a);
        BigDecimal numB = toDecimal(b);
        if (numA != null && numB != null) {
            return numA.compareTo(numB);
        }
        return String.valueOf(a).compareTo(String.valueOf(b));
    }

    private boolean containsValue(Object actual, Object expected) {
        if (actual == null || expected == null) {
            return false;
        }
        if (actual instanceof Collection<?> col) {
            for (Object item : col) {
                if (equalsSmart(item, expected)) {
                    return true;
                }
            }
            return false;
        }
        return String.valueOf(actual).contains(String.valueOf(expected));
    }

    private boolean inCollection(Object actual, Object expected) {
        if (actual == null || expected == null) {
            return false;
        }
        if (expected instanceof Collection<?> col) {
            for (Object item : col) {
                if (equalsSmart(actual, item)) {
                    return true;
                }
            }
            return false;
        }
        String[] parts = String.valueOf(expected).split(",");
        for (String p : parts) {
            if (equalsSmart(actual, p.trim())) {
                return true;
            }
        }
        return false;
    }

    private boolean isEmpty(Object val) {
        if (val == null) {
            return true;
        }
        if (val instanceof String s) {
            return s.isBlank();
        }
        if (val instanceof Collection<?> col) {
            return col.isEmpty();
        }
        if (val instanceof Map<?, ?> map) {
            return map.isEmpty();
        }
        return false;
    }

    private BigDecimal toDecimal(Object val) {
        if (val instanceof BigDecimal bd) {
            return bd;
        }
        if (val instanceof Number n) {
            return new BigDecimal(n.toString());
        }
        try {
            String s = String.valueOf(val).trim();
            if (s.isEmpty()) {
                return null;
            }
            return new BigDecimal(s);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
