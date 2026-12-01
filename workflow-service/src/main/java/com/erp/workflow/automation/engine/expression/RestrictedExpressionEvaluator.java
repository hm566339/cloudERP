package com.erp.workflow.automation.engine.expression;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sandboxed, restricted expression evaluator.
 * Strictly blocks Java reflection, ClassLoader, Runtime exec, arbitrary method calls,
 * and filesystem access. Allows only allowlisted navigation over execution context JSON
 * and basic boolean/arithmetic comparisons.
 */
@Component
@Slf4j
public class RestrictedExpressionEvaluator {

    private static final Pattern INTERPOLATION_PATTERN = Pattern.compile("\\{\\{\\s*([^}]+)\\s*\\}\\}");
    private static final Pattern NODE_PATH_PATTERN = Pattern.compile("\\$node\\[['\"]([^'\"]+)['\"]\\](\\.[a-zA-Z0-9_.\\[\\]]+)?");
    private static final Pattern TRIGGER_PATH_PATTERN = Pattern.compile("\\$trigger(\\.[a-zA-Z0-9_.\\[\\]]+)?");

    /**
     * Interpolates all {{ expression }} tokens in a text template using the execution context.
     *
     * @param template Template string (e.g. "Order {{ $trigger.orderId }} has amount {{ $node['calc'].total }}")
     * @param context Context map holding node output payloads
     * @return Resolved string with values replaced
     */
    public String interpolateTemplate(String template, Map<String, Object> context) {
        if (!StringUtils.hasText(template)) {
            return template;
        }

        Matcher matcher = INTERPOLATION_PATTERN.matcher(template);
        StringBuilder sb = new StringBuilder();

        while (matcher.find()) {
            String expr = matcher.group(1).trim();
            Object value = evaluateExpression(expr, context);
            String replacement = value != null ? Matcher.quoteReplacement(String.valueOf(value)) : "";
            matcher.appendReplacement(sb, replacement);
        }
        matcher.appendTail(sb);

        return sb.toString();
    }

    /**
     * Evaluates an individual expression or condition against the execution context.
     *
     * @param expression The expression to evaluate (e.g. "$trigger.amount > 50000" or "$node['step1'].status == 'APPROVED'")
     * @param context Map holding all node outputs: { "nodeId": { "output": { ... } } }
     * @return Resolved Object (Boolean, Number, String, Map, or null)
     */
    public Object evaluateExpression(String expression, Map<String, Object> context) {
        if (!StringUtils.hasText(expression)) {
            return null;
        }

        String trimmed = expression.trim();

        // 1. Check for Comparison Operators (>, >=, <, <=, ==, !=)
        if (containsComparison(trimmed)) {
            return evaluateCondition(trimmed, context);
        }

        // 2. Direct Value, Path, or Safe Arithmetic Resolution
        return resolveValueOrArithmetic(trimmed, context);
    }

    /**
     * Evaluates a boolean condition safely without arbitrary scripting.
     */
    public boolean evaluateCondition(String condition, Map<String, Object> context) {
        if (!StringUtils.hasText(condition)) {
            return false;
        }

        String expr = condition.trim();

        // Handle logical AND (&&)
        if (expr.contains("&&")) {
            String[] parts = expr.split("&&", 2);
            return evaluateCondition(parts[0], context) && evaluateCondition(parts[1], context);
        }

        // Handle logical OR (||)
        if (expr.contains("||")) {
            String[] parts = expr.split("\\|\\|", 2);
            return evaluateCondition(parts[0], context) || evaluateCondition(parts[1], context);
        }

        // Handle Negation (!...)
        if (expr.startsWith("!")) {
            return !evaluateCondition(expr.substring(1), context);
        }

        // Evaluate binary operators: ==, !=, >=, <=, >, <
        String op = extractOperator(expr);
        if (op != null) {
            int opIdx = expr.indexOf(op);
            String leftExpr = expr.substring(0, opIdx).trim();
            String rightExpr = expr.substring(opIdx + op.length()).trim();

            Object leftVal = resolveValueOrArithmetic(leftExpr, context);
            Object rightVal = resolveValueOrArithmetic(rightExpr, context);

            return compareValues(leftVal, op, rightVal);
        }

        // Truthy / Falsy evaluation
        Object val = resolveValueOrArithmetic(expr, context);
        if (val instanceof Boolean b) {
            return b;
        }
        return val != null && !Boolean.FALSE.equals(val) && !"false".equalsIgnoreCase(String.valueOf(val)) && !"0".equals(String.valueOf(val));
    }

    private boolean containsComparison(String expr) {
        return expr.contains("==") || expr.contains("!=") ||
                expr.contains(">=") || expr.contains("<=") ||
                expr.contains(">") || expr.contains("<");
    }

    private String extractOperator(String expr) {
        if (expr.contains("==")) return "==";
        if (expr.contains("!=")) return "!=";
        if (expr.contains(">=")) return ">=";
        if (expr.contains("<=")) return "<=";
        if (expr.contains(">")) return ">";
        if (expr.contains("<")) return "<";
        return null;
    }

    private boolean compareValues(Object left, String op, Object right) {
        if (left == null && right == null) {
            return "==".equals(op);
        }
        if (left == null || right == null) {
            return "!=".equals(op);
        }

        // Numeric comparison
        BigDecimal numLeft = tryParseNumber(left);
        BigDecimal numRight = tryParseNumber(right);

        if (numLeft != null && numRight != null) {
            int comp = numLeft.compareTo(numRight);
            return switch (op) {
                case "==" -> comp == 0;
                case "!=" -> comp != 0;
                case ">" -> comp > 0;
                case ">=" -> comp >= 0;
                case "<" -> comp < 0;
                case "<=" -> comp <= 0;
                default -> false;
            };
        }

        // String / Object equality comparison
        String sLeft = String.valueOf(left).trim();
        String sRight = String.valueOf(right).trim();

        // Strip quotes if present (e.g. 'APPROVED' -> APPROVED)
        if (sRight.startsWith("'") && sRight.endsWith("'") && sRight.length() >= 2) {
            sRight = sRight.substring(1, sRight.length() - 1);
        } else if (sRight.startsWith("\"") && sRight.endsWith("\"") && sRight.length() >= 2) {
            sRight = sRight.substring(1, sRight.length() - 1);
        }

        int strComp = sLeft.compareTo(sRight);
        return switch (op) {
            case "==" -> sLeft.equalsIgnoreCase(sRight);
            case "!=" -> !sLeft.equalsIgnoreCase(sRight);
            case ">" -> strComp > 0;
            case ">=" -> strComp >= 0;
            case "<" -> strComp < 0;
            case "<=" -> strComp <= 0;
            default -> false;
        };
    }

    private BigDecimal tryParseNumber(Object val) {
        if (val instanceof Number n) {
            return new BigDecimal(n.toString());
        }
        try {
            return new BigDecimal(String.valueOf(val).trim());
        } catch (Exception ex) {
            return null;
        }
    }

    /**
     * Resolves literal constants or deep node paths like $node['node1'].items[0].id or $trigger.status
     */
    @SuppressWarnings("unchecked")
    private Object resolvePathValue(String token, Map<String, Object> context) {
        if (token == null) return null;
        String trimmed = token.trim();

        // Handle string literals: 'text' or "text"
        if ((trimmed.startsWith("'") && trimmed.endsWith("'")) || (trimmed.startsWith("\"") && trimmed.endsWith("\""))) {
            if (trimmed.length() >= 2) {
                return trimmed.substring(1, trimmed.length() - 1);
            }
            return "";
        }

        // Handle boolean literals
        if ("true".equalsIgnoreCase(trimmed)) return Boolean.TRUE;
        if ("false".equalsIgnoreCase(trimmed)) return Boolean.FALSE;
        if ("null".equalsIgnoreCase(trimmed)) return null;

        // Handle numeric literals
        BigDecimal num = tryParseNumber(trimmed);
        if (num != null && !trimmed.startsWith("$")) {
            return num;
        }

        if (context == null || context.isEmpty()) {
            return null;
        }

        // Match $node['nodeId'].property
        Matcher nodeMatcher = NODE_PATH_PATTERN.matcher(trimmed);
        if (nodeMatcher.matches()) {
            String nodeId = nodeMatcher.group(1);
            String path = nodeMatcher.group(2); // e.g. ".output.items" or null

            Object nodeObj = context.get(nodeId);
            if (nodeObj == null) {
                return null;
            }

            if (!StringUtils.hasText(path)) {
                return nodeObj;
            }

            return navigatePath(nodeObj, path.substring(1)); // strip leading dot
        }

        // Match $trigger.property
        Matcher triggerMatcher = TRIGGER_PATH_PATTERN.matcher(trimmed);
        if (triggerMatcher.matches()) {
            String path = triggerMatcher.group(1);
            Object triggerObj = context.get("$trigger");
            if (triggerObj == null) {
                // Check if context has a root trigger node
                triggerObj = context.get("trigger");
            }

            if (triggerObj == null) {
                return null;
            }
            if (!StringUtils.hasText(path)) {
                return triggerObj;
            }
            return navigatePath(triggerObj, path.substring(1));
        }

        // If not matched, try generic path lookup on context
        return navigatePath(context, trimmed);
    }

    @SuppressWarnings("unchecked")
    private Object navigatePath(Object root, String path) {
        if (root == null || !StringUtils.hasText(path)) {
            return root;
        }

        String[] segments = path.split("\\.");
        Object current = root;

        for (String segment : segments) {
            if (current == null) {
                return null;
            }

            // Check array indexing: e.g. items[0]
            if (segment.contains("[") && segment.endsWith("]")) {
                int openIdx = segment.indexOf('[');
                String propName = segment.substring(0, openIdx);
                String indexStr = segment.substring(openIdx + 1, segment.length() - 1);

                if (StringUtils.hasText(propName)) {
                    if (current instanceof Map<?, ?> map) {
                        current = map.get(propName);
                    } else {
                        return null;
                    }
                }

                try {
                    int idx = Integer.parseInt(indexStr);
                    if (current instanceof List<?> list && idx >= 0 && idx < list.size()) {
                        current = list.get(idx);
                    } else {
                        return null;
                    }
                } catch (NumberFormatException e) {
                    return null;
                }
            } else {
                if (current instanceof Map<?, ?> map) {
                    current = map.get(segment);
                } else {
                    return null;
                }
            }
        }

        return current;
    }

    private Object resolveValueOrArithmetic(String token, Map<String, Object> context) {
        if (!StringUtils.hasText(token)) {
            return null;
        }
        String trimmed = token.trim();

        // Preserve quoted literals, booleans, null, plain numbers, and single path lookups directly
        if ((trimmed.startsWith("'") && trimmed.endsWith("'") && trimmed.length() >= 2)
                || (trimmed.startsWith("\"") && trimmed.endsWith("\"") && trimmed.length() >= 2)
                || "true".equalsIgnoreCase(trimmed)
                || "false".equalsIgnoreCase(trimmed)
                || "null".equalsIgnoreCase(trimmed)
                || tryParseNumber(trimmed) != null
                || NODE_PATH_PATTERN.matcher(trimmed).matches()
                || TRIGGER_PATH_PATTERN.matcher(trimmed).matches()) {
            return resolvePathValue(trimmed, context);
        }

        if (containsArithmeticOperatorOutsideQuotes(trimmed)) {
            return evaluateArithmetic(trimmed, context);
        }

        return resolvePathValue(trimmed, context);
    }

    private boolean containsArithmeticOperatorOutsideQuotes(String expr) {
        boolean inSingle = false;
        boolean inDouble = false;
        for (int i = 0; i < expr.length(); i++) {
            char c = expr.charAt(i);
            if (c == '\'' && !inDouble) {
                inSingle = !inSingle;
            } else if (c == '"' && !inSingle) {
                inDouble = !inDouble;
            } else if (!inSingle && !inDouble && (c == '+' || c == '-' || c == '*' || c == '/')) {
                return true;
            }
        }
        return false;
    }

    private BigDecimal evaluateArithmetic(String expr, Map<String, Object> context) {
        try {
            ArithmeticParser parser = new ArithmeticParser(expr, context);
            BigDecimal result = parser.parseExpression();
            parser.skipWhitespace();
            if (result == null || parser.pos < expr.length()) {
                return null;
            }
            BigDecimal normalized = result.stripTrailingZeros();
            if (normalized.scale() < 0) {
                normalized = normalized.setScale(0);
            }
            return normalized;
        } catch (Exception ex) {
            log.debug("Failed to evaluate arithmetic expression '{}': {}", expr, ex.getMessage());
            return null;
        }
    }

    private final class ArithmeticParser {
        private final String input;
        private final Map<String, Object> context;
        private int pos = 0;

        private ArithmeticParser(String input, Map<String, Object> context) {
            this.input = input;
            this.context = context;
        }

        void skipWhitespace() {
            while (pos < input.length() && Character.isWhitespace(input.charAt(pos))) {
                pos++;
            }
        }

        BigDecimal parseExpression() {
            BigDecimal left = parseTerm();
            if (left == null) return null;
            while (true) {
                skipWhitespace();
                if (pos >= input.length()) break;
                char op = input.charAt(pos);
                if (op != '+' && op != '-') break;
                pos++;
                BigDecimal right = parseTerm();
                if (right == null) return null;
                left = (op == '+') ? left.add(right) : left.subtract(right);
            }
            return left;
        }

        BigDecimal parseTerm() {
            BigDecimal left = parseFactor();
            if (left == null) return null;
            while (true) {
                skipWhitespace();
                if (pos >= input.length()) break;
                char op = input.charAt(pos);
                if (op != '*' && op != '/') break;
                pos++;
                BigDecimal right = parseFactor();
                if (right == null) return null;
                if (op == '*') {
                    left = left.multiply(right);
                } else {
                    if (right.compareTo(BigDecimal.ZERO) == 0) {
                        log.warn("Division by zero in automation expression '{}'", input);
                        return null;
                    }
                    left = left.divide(right, 4, RoundingMode.HALF_UP);
                }
            }
            return left;
        }

        BigDecimal parseFactor() {
            skipWhitespace();
            if (pos >= input.length()) return null;

            char c = input.charAt(pos);
            if (c == '+') {
                pos++;
                return parseFactor();
            }
            if (c == '-') {
                pos++;
                BigDecimal val = parseFactor();
                return val != null ? val.negate() : null;
            }
            if (c == '(') {
                pos++;
                BigDecimal val = parseExpression();
                skipWhitespace();
                if (val == null || pos >= input.length() || input.charAt(pos) != ')') {
                    return null;
                }
                pos++;
                return val;
            }
            if (Character.isDigit(c) || c == '.') {
                int start = pos;
                while (pos < input.length() && (Character.isDigit(input.charAt(pos)) || input.charAt(pos) == '.')) {
                    pos++;
                }
                return tryParseNumber(input.substring(start, pos));
            }
            if (c == '$') {
                int start = pos;
                boolean inBracket = false;
                boolean inSingle = false;
                boolean inDouble = false;
                pos++;
                while (pos < input.length()) {
                    char ch = input.charAt(pos);
                    if (inBracket) {
                        if (ch == '\'' && !inDouble) inSingle = !inSingle;
                        else if (ch == '"' && !inSingle) inDouble = !inDouble;
                        else if (ch == ']' && !inSingle && !inDouble) inBracket = false;
                        pos++;
                    } else if (ch == '[') {
                        inBracket = true;
                        pos++;
                    } else if (Character.isLetterOrDigit(ch) || ch == '_' || ch == '.') {
                        pos++;
                    } else {
                        break;
                    }
                }
                String pathToken = input.substring(start, pos);
                if (!TRIGGER_PATH_PATTERN.matcher(pathToken).matches() && !NODE_PATH_PATTERN.matcher(pathToken).matches()) {
                    return null;
                }
                Object resolved = resolvePathValue(pathToken, context);
                return resolved != null ? tryParseNumber(resolved) : null;
            }

            return null;
        }
    }
}
