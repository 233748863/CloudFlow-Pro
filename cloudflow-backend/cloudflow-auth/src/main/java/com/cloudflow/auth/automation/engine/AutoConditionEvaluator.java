package com.cloudflow.auth.automation.engine;

import com.cloudflow.auth.automation.dto.AutoConditionItemDTO;
import com.cloudflow.common.core.exception.ServiceException;
import com.fasterxml.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * 白名单安全条件求值器（严禁 eval / JS / SpEL 脚本执行）。
 * 仅支持：EQ / NEQ / GT / GTE / LT / LTE / IN / CONTAINS / CHANGED_TO。
 */
public final class AutoConditionEvaluator {

    public static final Set<String> ALLOWED_OPERATORS = Set.of(
            "EQ", "NEQ", "GT", "GTE", "LT", "LTE", "IN", "CONTAINS", "CHANGED_TO"
    );

    private AutoConditionEvaluator() {
    }

    /**
     * 校验条件操作符是否属于受控白名单。
     */
    public static void validateConditions(List<AutoConditionItemDTO> conditions) {
        if (conditions == null) {
            return;
        }
        for (AutoConditionItemDTO item : conditions) {
            if (item == null || item.getField() == null || item.getField().isBlank()) {
                throw new ServiceException("条件字段路径不能为空", 400);
            }
            String op = item.getOperator() == null ? "" : item.getOperator().trim().toUpperCase(Locale.ROOT);
            if (!ALLOWED_OPERATORS.contains(op)) {
                throw new ServiceException("不支持的条件操作符: " + item.getOperator(), 400);
            }
        }
    }

    /**
     * 按 AND / OR 逻辑评估条件组。
     */
    public static boolean matchesAll(List<AutoConditionItemDTO> conditions, String logicOperator, JsonNode payloadRoot) {
        if (conditions == null || conditions.isEmpty()) {
            return true;
        }
        boolean useOr = "OR".equalsIgnoreCase(logicOperator);
        for (AutoConditionItemDTO condition : conditions) {
            boolean matched = evaluateSingle(condition, payloadRoot);
            if (useOr && matched) {
                return true;
            }
            if (!useOr && !matched) {
                return false;
            }
        }
        return !useOr;
    }

    public static boolean evaluateSingle(AutoConditionItemDTO condition, JsonNode payloadRoot) {
        if (condition == null) {
            return true;
        }
        String op = condition.getOperator() == null ? "" : condition.getOperator().trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_OPERATORS.contains(op)) {
            throw new ServiceException("非法条件操作符: " + condition.getOperator(), 400);
        }
        JsonNode actualNode = resolveField(payloadRoot, condition.getField());
        String actualText = nodeToText(actualNode);
        String expected = condition.getValue() == null ? "" : condition.getValue().trim();

        return switch (op) {
            case "EQ" -> equalsNormalized(actualText, expected);
            case "NEQ" -> !equalsNormalized(actualText, expected);
            case "GT" -> compareNumbers(actualText, expected) > 0;
            case "GTE" -> compareNumbers(actualText, expected) >= 0;
            case "LT" -> compareNumbers(actualText, expected) < 0;
            case "LTE" -> compareNumbers(actualText, expected) <= 0;
            case "IN" -> Arrays.stream(expected.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .anyMatch(item -> equalsNormalized(actualText, item));
            case "CONTAINS" -> actualText != null && actualText.contains(expected);
            case "CHANGED_TO" -> evaluateChangedTo(condition, payloadRoot, actualText, expected);
            default -> false;
        };
    }

    /**
     * 按点号路径解析载荷字段（支持 trigger.amount 或直接 amount）。
     */
    public static JsonNode resolveField(JsonNode root, String path) {
        if (root == null || root.isMissingNode() || path == null || path.isBlank()) {
            return null;
        }
        String cleanPath = path.trim();
        if (cleanPath.startsWith("trigger.")) {
            JsonNode direct = walkPath(root, cleanPath);
            if (direct != null) {
                return direct;
            }
            return walkPath(root, cleanPath.substring("trigger.".length()));
        }
        return walkPath(root, cleanPath);
    }

    private static boolean evaluateChangedTo(
            AutoConditionItemDTO condition,
            JsonNode payloadRoot,
            String actualText,
            String expectedTo) {
        if (!equalsNormalized(actualText, expectedTo)) {
            return false;
        }
        String rawField = condition.getField().trim();
        String leafField = rawField.startsWith("trigger.") ? rawField.substring("trigger.".length()) : rawField;
        JsonNode prevNode = walkPath(payloadRoot, "previous." + leafField);
        if (prevNode == null) {
            prevNode = walkPath(payloadRoot, "from" + capitalize(leafField));
        }
        String prevText = nodeToText(prevNode);
        if (condition.getFromValue() != null && !condition.getFromValue().isBlank()) {
            return equalsNormalized(prevText, condition.getFromValue().trim());
        }
        return !equalsNormalized(prevText, expectedTo);
    }

    private static JsonNode walkPath(JsonNode root, String dotPath) {
        String[] segments = dotPath.split("\\.");
        JsonNode current = root;
        for (String segment : segments) {
            if (current == null || current.isMissingNode() || current.isNull()) {
                return null;
            }
            current = current.get(segment);
        }
        return current;
    }

    private static String nodeToText(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return null;
        }
        if (node.isNumber()) {
            return node.decimalValue().stripTrailingZeros().toPlainString();
        }
        return node.asText();
    }

    private static boolean equalsNormalized(String actual, String expected) {
        if (actual == null) {
            return expected == null || expected.isEmpty();
        }
        BigDecimal aNum = tryBigDecimal(actual);
        BigDecimal eNum = tryBigDecimal(expected);
        if (aNum != null && eNum != null) {
            return aNum.compareTo(eNum) == 0;
        }
        return Objects.equals(actual.trim(), expected == null ? "" : expected.trim());
    }

    private static int compareNumbers(String actual, String expected) {
        BigDecimal aNum = tryBigDecimal(actual);
        BigDecimal eNum = tryBigDecimal(expected);
        if (aNum == null || eNum == null) {
            return -1;
        }
        return aNum.compareTo(eNum);
    }

    private static BigDecimal tryBigDecimal(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(value.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String capitalize(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }
}
