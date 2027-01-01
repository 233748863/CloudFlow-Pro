package com.cloudflow.auth.report.semantic.ast;

import com.cloudflow.common.core.exception.ServiceException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * BI 零自由 SQL 白名单 AST 校验器与安全编译器（V2-BI-01）。
 * 仅允许白名单聚合函数（SUM/AVG/COUNT/COUNT_DISTINCT/MAX/MIN）、SAFE_DIV(a, b) 与四则运算括号，
 * 严禁任何 SQL 关键字、子查询、字符串字面量、注释、分号及未注册字段标识符。
 */
@Component
public class SafeMetricAstParser {

    public static final int MAX_AST_DEPTH = 8;
    public static final int MAX_AST_NODES = 64;
    public static final int MAX_FORMULA_LENGTH = 500;

    public static final Set<String> ALLOWED_AGG_FUNCTIONS = Set.of(
            "SUM", "AVG", "COUNT", "COUNT_DISTINCT", "MAX", "MIN"
    );
    public static final Set<String> ALLOWED_SAFE_FUNCTIONS = Set.of("SAFE_DIV");
    public static final Set<String> ALLOWED_BINARY_OPS = Set.of("+", "-", "*", "/");

    private static final Pattern SAFE_IDENTIFIER = Pattern.compile("^[A-Za-z][A-Za-z0-9_]{0,63}$");
    private static final Set<String> FORBIDDEN_KEYWORDS = Set.of(
            "SELECT", "FROM", "WHERE", "UNION", "DROP", "DELETE", "UPDATE", "INSERT",
            "ALTER", "CREATE", "EXEC", "EXECUTE", "SLEEP", "BENCHMARK", "CASE", "WHEN",
            "THEN", "ELSE", "END", "OR", "AND", "NOT", "INTO", "OUTFILE", "LOAD_FILE",
            "INFORMATION_SCHEMA", "TABLE", "DATABASE", "SCHEMA", "HAVING", "GROUP",
            "ORDER", "LIMIT", "JOIN", "SUBSTRING", "CONCAT", "CAST", "CONVERT", "CHAR", "HEX",
            "NULL", "TRUE", "FALSE"
    );

    private final ObjectMapper objectMapper;

    public SafeMetricAstParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * 解析受控公式字符串并编译校验，输出标准化 AST 与安全编译表达式。
     */
    public CompiledMetricExpr parseAndCompileFormula(String formula, Set<String> allowedFields) {
        if (formula == null || formula.isBlank()) {
            throw new ServiceException("计算指标公式不能为空", 400);
        }
        String trimmed = formula.trim();
        if (trimmed.length() > MAX_FORMULA_LENGTH) {
            throw new ServiceException("计算指标公式长度不能超过 500 个字符", 400);
        }
        rejectDangerousRawTokens(trimmed);
        List<Token> tokens = tokenize(trimmed);
        RecursiveParser parser = new RecursiveParser(tokens);
        MetricExprNode ast = parser.parseExpression();
        if (!parser.isAtEnd()) {
            throw new ServiceException("计算指标公式存在非法多余片段: " + parser.peek().text(), 400);
        }
        return compileAst(ast, allowedFields);
    }

    /**
     * 校验结构化 AST 并编译为受控安全聚合表达式。
     */
    public CompiledMetricExpr compileAst(MetricExprNode rawAst, Set<String> allowedFields) {
        if (rawAst == null) {
            throw new ServiceException("计算指标 AST 不能为空", 400);
        }
        if (allowedFields == null || allowedFields.isEmpty()) {
            throw new ServiceException("当前数据集未注册白名单字段，禁止编译计算指标", 400);
        }
        Map<String, String> normalizedFieldMap = new LinkedHashMap<>();
        for (String field : allowedFields) {
            if (field != null && SAFE_IDENTIFIER.matcher(field.trim()).matches()) {
                normalizedFieldMap.put(field.trim().toUpperCase(Locale.ROOT), field.trim());
            }
        }
        if (normalizedFieldMap.isEmpty()) {
            throw new ServiceException("数据集白名单字段无效", 400);
        }

        NodeCounter counter = new NodeCounter();
        Set<String> referencedFields = new LinkedHashSet<>();
        MetricExprNode sanitizedAst = validateAndNormalize(rawAst, normalizedFieldMap, 1, false, counter, referencedFields);
        if (referencedFields.isEmpty()) {
            throw new ServiceException("计算指标必须至少引用一个数据集白名单度量字段", 400);
        }

        StringBuilder compiledBuilder = new StringBuilder();
        emitCompiledExpression(sanitizedAst, compiledBuilder);
        StringBuilder displayBuilder = new StringBuilder();
        emitDisplayExpression(sanitizedAst, displayBuilder);

        String canonicalJson;
        try {
            canonicalJson = objectMapper.writeValueAsString(sanitizedAst);
        } catch (Exception ex) {
            throw new ServiceException("指标 AST 序列化失败", 500, ex);
        }
        return new CompiledMetricExpr(
                sanitizedAst,
                compiledBuilder.toString(),
                displayBuilder.toString(),
                List.copyOf(referencedFields),
                canonicalJson);
    }

    /**
     * 内存安全试算求值器：用于单元测试和前端预览校验，SAFE_DIV 在分母为 0 时安全返回 0。
     */
    public BigDecimal evaluate(MetricExprNode ast, Map<String, BigDecimal> aggregatedFieldValues) {
        if (ast == null || ast.getNodeType() == null) {
            throw new ServiceException("待求值指标 AST 为空", 400);
        }
        String type = ast.getNodeType().trim().toUpperCase(Locale.ROOT);
        return switch (type) {
            case "NUMBER" -> ast.getNumberValue() == null ? BigDecimal.ZERO : ast.getNumberValue();
            case "FIELD" -> lookupValue(ast.getField(), aggregatedFieldValues);
            case "AGG" -> {
                String key = ast.getFunc().toUpperCase(Locale.ROOT) + "(" + ast.getField().toUpperCase(Locale.ROOT) + ")";
                BigDecimal aggVal = lookupValueOrNull(key, aggregatedFieldValues);
                yield aggVal != null ? aggVal : lookupValue(ast.getField(), aggregatedFieldValues);
            }
            case "FUNC" -> {
                if ("SAFE_DIV".equalsIgnoreCase(ast.getFunc())) {
                    BigDecimal numerator = evaluate(ast.getArgs().get(0), aggregatedFieldValues);
                    BigDecimal denominator = evaluate(ast.getArgs().get(1), aggregatedFieldValues);
                    if (denominator == null || denominator.compareTo(BigDecimal.ZERO) == 0) {
                        yield BigDecimal.ZERO;
                    }
                    yield numerator.divide(denominator, 6, RoundingMode.HALF_UP);
                }
                throw new ServiceException("不支持的安全函数: " + ast.getFunc(), 400);
            }
            case "BINARY" -> {
                BigDecimal left = evaluate(ast.getLeft(), aggregatedFieldValues);
                BigDecimal right = evaluate(ast.getRight(), aggregatedFieldValues);
                yield switch (ast.getOp()) {
                    case "+" -> left.add(right);
                    case "-" -> left.subtract(right);
                    case "*" -> left.multiply(right);
                    case "/" -> right.compareTo(BigDecimal.ZERO) == 0
                            ? BigDecimal.ZERO
                            : left.divide(right, 6, RoundingMode.HALF_UP);
                    default -> throw new ServiceException("不支持的二元运算符: " + ast.getOp(), 400);
                };
            }
            default -> throw new ServiceException("不支持的 AST 节点类型: " + type, 400);
        };
    }

    private MetricExprNode validateAndNormalize(
            MetricExprNode node,
            Map<String, String> allowedFields,
            int depth,
            boolean insideAgg,
            NodeCounter counter,
            Set<String> referencedFields) {
        if (node == null) {
            throw new ServiceException("AST 节点不能为空", 400);
        }
        if (depth > MAX_AST_DEPTH) {
            throw new ServiceException("计算指标公式嵌套深度超出硬上限(" + MAX_AST_DEPTH + ")", 400);
        }
        if (++counter.count > MAX_AST_NODES) {
            throw new ServiceException("计算指标公式节点数量超出硬上限(" + MAX_AST_NODES + ")", 400);
        }
        String nodeType = node.getNodeType() == null ? "" : node.getNodeType().trim().toUpperCase(Locale.ROOT);
        return switch (nodeType) {
            case "FIELD" -> {
                String canonicalField = requireAllowedField(node.getField(), allowedFields);
                referencedFields.add(canonicalField);
                yield MetricExprNode.fieldNode(canonicalField);
            }
            case "NUMBER" -> {
                if (node.getNumberValue() == null) {
                    throw new ServiceException("数值常量节点缺少有效数值", 400);
                }
                yield MetricExprNode.numberNode(node.getNumberValue());
            }
            case "AGG" -> {
                if (insideAgg) {
                    throw new ServiceException("禁止嵌套聚合函数", 400);
                }
                String func = node.getFunc() == null ? "" : node.getFunc().trim().toUpperCase(Locale.ROOT);
                if (!ALLOWED_AGG_FUNCTIONS.contains(func)) {
                    throw new ServiceException("聚合函数不在白名单中: " + node.getFunc(), 400);
                }
                String targetField = node.getField();
                if ((targetField == null || targetField.isBlank())
                        && node.getArgs() != null && node.getArgs().size() == 1
                        && "FIELD".equalsIgnoreCase(node.getArgs().get(0).getNodeType())) {
                    targetField = node.getArgs().get(0).getField();
                }
                if (node.getArgs() != null && !node.getArgs().isEmpty()) {
                    if (node.getArgs().size() != 1 || !"FIELD".equalsIgnoreCase(node.getArgs().get(0).getNodeType())) {
                        throw new ServiceException("聚合函数 " + func + " 仅允许传入单个白名单字段", 400);
                    }
                }
                String canonicalField = requireAllowedField(targetField, allowedFields);
                referencedFields.add(canonicalField);
                yield MetricExprNode.aggNode(func, canonicalField);
            }
            case "FUNC" -> {
                String func = node.getFunc() == null ? "" : node.getFunc().trim().toUpperCase(Locale.ROOT);
                if (!ALLOWED_SAFE_FUNCTIONS.contains(func)) {
                    throw new ServiceException("函数不在白名单中: " + node.getFunc(), 400);
                }
                List<MetricExprNode> args = node.getArgs();
                if (args == null || args.size() != 2) {
                    throw new ServiceException("SAFE_DIV 函数必须恰好传入 2 个参数", 400);
                }
                MetricExprNode first = validateAndNormalize(args.get(0), allowedFields, depth + 1, insideAgg, counter, referencedFields);
                MetricExprNode second = validateAndNormalize(args.get(1), allowedFields, depth + 1, insideAgg, counter, referencedFields);
                yield MetricExprNode.funcNode(func, List.of(first, second));
            }
            case "BINARY" -> {
                String op = node.getOp() == null ? "" : node.getOp().trim();
                if (!ALLOWED_BINARY_OPS.contains(op)) {
                    throw new ServiceException("运算符不在白名单中: " + node.getOp(), 400);
                }
                MetricExprNode left = validateAndNormalize(node.getLeft(), allowedFields, depth + 1, insideAgg, counter, referencedFields);
                MetricExprNode right = validateAndNormalize(node.getRight(), allowedFields, depth + 1, insideAgg, counter, referencedFields);
                yield MetricExprNode.binaryNode(op, left, right);
            }
            default -> throw new ServiceException("未知的 AST 节点类型: " + node.getNodeType(), 400);
        };
    }

    private String requireAllowedField(String fieldCode, Map<String, String> allowedFields) {
        if (fieldCode == null || fieldCode.isBlank()) {
            throw new ServiceException("字段标识符不能为空", 400);
        }
        String trimmed = fieldCode.trim();
        if (!SAFE_IDENTIFIER.matcher(trimmed).matches()) {
            throw new ServiceException("字段标识符格式非法: " + trimmed, 400);
        }
        String upper = trimmed.toUpperCase(Locale.ROOT);
        if (FORBIDDEN_KEYWORDS.contains(upper)) {
            throw new ServiceException("检测到禁止的 SQL 关键字: " + trimmed, 400);
        }
        String matched = allowedFields.get(upper);
        if (matched == null) {
            throw new ServiceException("字段不在当前数据集白名单中: " + trimmed, 400);
        }
        return matched;
    }

    private void emitCompiledExpression(MetricExprNode node, StringBuilder sb) {
        String type = node.getNodeType();
        if ("FIELD".equals(type)) {
            sb.append(node.getField());
        } else if ("NUMBER".equals(type)) {
            sb.append(node.getNumberValue().stripTrailingZeros().toPlainString());
        } else if ("AGG".equals(type)) {
            if ("COUNT_DISTINCT".equals(node.getFunc())) {
                sb.append("COUNT(DISTINCT ").append(node.getField()).append(')');
            } else {
                sb.append(node.getFunc()).append('(').append(node.getField()).append(')');
            }
        } else if ("FUNC".equals(type)) {
            // SAFE_DIV(a, b) -> CASE WHEN (b) = 0 THEN 0 ELSE (a) / (b) END
            sb.append("CASE WHEN (");
            emitCompiledExpression(node.getArgs().get(1), sb);
            sb.append(") = 0 THEN 0 ELSE (");
            emitCompiledExpression(node.getArgs().get(0), sb);
            sb.append(") / (");
            emitCompiledExpression(node.getArgs().get(1), sb);
            sb.append(") END");
        } else if ("BINARY".equals(type)) {
            sb.append('(');
            emitCompiledExpression(node.getLeft(), sb);
            sb.append(' ').append(node.getOp()).append(' ');
            emitCompiledExpression(node.getRight(), sb);
            sb.append(')');
        }
    }

    private void emitDisplayExpression(MetricExprNode node, StringBuilder sb) {
        String type = node.getNodeType();
        if ("FIELD".equals(type)) {
            sb.append(node.getField());
        } else if ("NUMBER".equals(type)) {
            sb.append(node.getNumberValue().stripTrailingZeros().toPlainString());
        } else if ("AGG".equals(type)) {
            sb.append(node.getFunc()).append('(').append(node.getField()).append(')');
        } else if ("FUNC".equals(type)) {
            sb.append(node.getFunc()).append('(');
            emitDisplayExpression(node.getArgs().get(0), sb);
            sb.append(", ");
            emitDisplayExpression(node.getArgs().get(1), sb);
            sb.append(')');
        } else if ("BINARY".equals(type)) {
            sb.append('(');
            emitDisplayExpression(node.getLeft(), sb);
            sb.append(' ').append(node.getOp()).append(' ');
            emitDisplayExpression(node.getRight(), sb);
            sb.append(')');
        }
    }

    private void rejectDangerousRawTokens(String raw) {
        if (raw.contains(";") || raw.contains("'") || raw.contains("\"") || raw.contains("`")
                || raw.contains("--") || raw.contains("/*") || raw.contains("*/")
                || raw.contains("#") || raw.contains("\\") || raw.contains("$")) {
            throw new ServiceException("安全门禁拦截：计算指标公式严禁包含分号、引号、注释或特殊注入字符", 400);
        }
        if (raw.codePoints().anyMatch(cp -> cp < 32 || cp == 127)) {
            throw new ServiceException("安全门禁拦截：公式包含非法控制字符", 400);
        }
    }

    private List<Token> tokenize(String input) {
        List<Token> tokens = new ArrayList<>();
        int index = 0;
        int len = input.length();
        while (index < len) {
            char ch = input.charAt(index);
            if (Character.isWhitespace(ch)) {
                index++;
                continue;
            }
            if (ch == '(') {
                tokens.add(new Token(TokenType.LPAREN, "("));
                index++;
            } else if (ch == ')') {
                tokens.add(new Token(TokenType.RPAREN, ")"));
                index++;
            } else if (ch == ',') {
                tokens.add(new Token(TokenType.COMMA, ","));
                index++;
            } else if (ch == '+' || ch == '-' || ch == '*' || ch == '/') {
                tokens.add(new Token(TokenType.OPERATOR, String.valueOf(ch)));
                index++;
            } else if (Character.isDigit(ch)) {
                int start = index;
                boolean seenDot = false;
                while (index < len) {
                    char c = input.charAt(index);
                    if (Character.isDigit(c)) {
                        index++;
                    } else if (c == '.' && !seenDot) {
                        seenDot = true;
                        index++;
                    } else {
                        break;
                    }
                }
                String numStr = input.substring(start, index);
                if (numStr.endsWith(".")) {
                    throw new ServiceException("非法数值格式: " + numStr, 400);
                }
                tokens.add(new Token(TokenType.NUMBER, numStr));
            } else if (Character.isLetter(ch)) {
                int start = index;
                while (index < len) {
                    char c = input.charAt(index);
                    if (Character.isLetterOrDigit(c) || c == '_') {
                        index++;
                    } else {
                        break;
                    }
                }
                String ident = input.substring(start, index);
                String upper = ident.toUpperCase(Locale.ROOT);
                if (FORBIDDEN_KEYWORDS.contains(upper)) {
                    throw new ServiceException("安全门禁拦截：禁止使用 SQL 关键字 " + ident, 400);
                }
                tokens.add(new Token(TokenType.IDENT, ident));
            } else {
                throw new ServiceException("安全门禁拦截：公式包含非法字符 '" + ch + "'", 400);
            }
        }
        return tokens;
    }

    private static BigDecimal lookupValue(String key, Map<String, BigDecimal> values) {
        BigDecimal found = lookupValueOrNull(key, values);
        return found == null ? BigDecimal.ZERO : found;
    }

    private static BigDecimal lookupValueOrNull(String key, Map<String, BigDecimal> values) {
        if (key == null || values == null || values.isEmpty()) {
            return null;
        }
        if (values.containsKey(key)) {
            return values.get(key);
        }
        for (Map.Entry<String, BigDecimal> entry : values.entrySet()) {
            if (entry.getKey() != null && entry.getKey().equalsIgnoreCase(key)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private enum TokenType {
        IDENT, NUMBER, OPERATOR, LPAREN, RPAREN, COMMA
    }

    private record Token(TokenType type, String text) {
    }

    private static final class NodeCounter {
        private int count;
    }

    private static final class RecursiveParser {
        private final List<Token> tokens;
        private int pos;

        private RecursiveParser(List<Token> tokens) {
            this.tokens = tokens;
        }

        private boolean isAtEnd() {
            return pos >= tokens.size();
        }

        private Token peek() {
            return tokens.get(pos);
        }

        private Token advance() {
            return tokens.get(pos++);
        }

        private MetricExprNode parseExpression() {
            MetricExprNode left = parseTerm();
            while (!isAtEnd() && peek().type() == TokenType.OPERATOR
                    && ("+".equals(peek().text()) || "-".equals(peek().text()))) {
                String op = advance().text();
                MetricExprNode right = parseTerm();
                left = MetricExprNode.binaryNode(op, left, right);
            }
            return left;
        }

        private MetricExprNode parseTerm() {
            MetricExprNode left = parseFactor();
            while (!isAtEnd() && peek().type() == TokenType.OPERATOR
                    && ("*".equals(peek().text()) || "/".equals(peek().text()))) {
                String op = advance().text();
                MetricExprNode right = parseFactor();
                left = MetricExprNode.binaryNode(op, left, right);
            }
            return left;
        }

        private MetricExprNode parseFactor() {
            if (isAtEnd()) {
                throw new ServiceException("计算指标公式不完整，缺少操作数", 400);
            }
            Token token = peek();
            if (token.type() == TokenType.LPAREN) {
                advance();
                MetricExprNode inner = parseExpression();
                if (isAtEnd() || peek().type() != TokenType.RPAREN) {
                    throw new ServiceException("计算指标公式括号未闭合", 400);
                }
                advance();
                return inner;
            }
            if (token.type() == TokenType.NUMBER) {
                advance();
                try {
                    return MetricExprNode.numberNode(new BigDecimal(token.text()));
                } catch (NumberFormatException ex) {
                    throw new ServiceException("无效数值常量: " + token.text(), 400);
                }
            }
            if (token.type() == TokenType.IDENT) {
                advance();
                String ident = token.text();
                if (!isAtEnd() && peek().type() == TokenType.LPAREN) {
                    return parseFunctionCall(ident);
                }
                return MetricExprNode.fieldNode(ident);
            }
            throw new ServiceException("意外的公式符号: " + token.text(), 400);
        }

        private MetricExprNode parseFunctionCall(String funcName) {
            advance(); // consume '('
            String upper = funcName.toUpperCase(Locale.ROOT);
            List<MetricExprNode> args = new ArrayList<>();
            if (!isAtEnd() && peek().type() != TokenType.RPAREN) {
                args.add(parseExpression());
                while (!isAtEnd() && peek().type() == TokenType.COMMA) {
                    advance();
                    args.add(parseExpression());
                }
            }
            if (isAtEnd() || peek().type() != TokenType.RPAREN) {
                throw new ServiceException("函数 " + funcName + " 括号未闭合", 400);
            }
            advance(); // consume ')'

            if (ALLOWED_AGG_FUNCTIONS.contains(upper)) {
                if (args.size() != 1 || !"FIELD".equals(args.get(0).getNodeType())) {
                    throw new ServiceException("聚合函数 " + upper + " 仅允许接收单个数据集白名单字段", 400);
                }
                return MetricExprNode.aggNode(upper, args.get(0).getField());
            }
            if (ALLOWED_SAFE_FUNCTIONS.contains(upper)) {
                return MetricExprNode.funcNode(upper, args);
            }
            throw new ServiceException("函数不在允许的白名单中: " + funcName, 400);
        }
    }
}
