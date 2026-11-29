package com.erp.workflow.automation.engine.expression;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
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

        // 2. Direct Value / Path Resolution
        return resolvePathValue(trimmed, context);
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

            Object leftVal = resolvePathValue(leftExpr, context);
            Object rightVal = resolvePathValue(rightExpr, context);

            return compareValues(leftVal, op, rightVal);
        }

        // Truthy / Falsy evaluation
        Object val = resolvePathValue(expr, context);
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
}
