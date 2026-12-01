package com.erp.workflow.automation.engine.expression;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class RestrictedExpressionEvaluatorTest {

    private RestrictedExpressionEvaluator evaluator;
    private Map<String, Object> context;

    @BeforeEach
    void setUp() {
        evaluator = new RestrictedExpressionEvaluator();
        context = new HashMap<>();

        Map<String, Object> triggerData = new HashMap<>();
        triggerData.put("orderId", "ORD-1001");
        triggerData.put("amount", new BigDecimal("75000.50"));
        triggerData.put("status", "APPROVED");
        triggerData.put("isUrgent", true);

        Map<String, Object> calcData = new HashMap<>();
        calcData.put("subtotal", 68000.0);
        calcData.put("taxRate", 0.18);
        calcData.put("taxAmount", 12240.0);

        Map<String, Object> item1 = new HashMap<>();
        item1.put("sku", "RAW-STEEL-01");
        item1.put("qty", 50);

        Map<String, Object> item2 = new HashMap<>();
        item2.put("sku", "RAW-ALUM-02");
        item2.put("qty", 100);

        Map<String, Object> queryData = new HashMap<>();
        queryData.put("items", List.of(item1, item2));

        context.put("$trigger", triggerData);
        context.put("trigger", triggerData);
        context.put("calc", calcData);
        context.put("query", queryData);
    }

    @Test
    @DisplayName("Should successfully interpolate {{ ... }} template tokens")
    void testTemplateInterpolation() {
        String template = "Processing order {{ $trigger.orderId }} with amount {{ $trigger.amount }} and tax {{ $node['calc'].taxAmount }}.";
        String resolved = evaluator.interpolateTemplate(template, context);

        assertEquals("Processing order ORD-1001 with amount 75000.50 and tax 12240.0.", resolved);
    }

    @Test
    @DisplayName("Should evaluate numeric comparisons: >, >=, <, <=")
    void testNumericComparisons() {
        assertTrue(evaluator.evaluateCondition("$trigger.amount > 50000", context));
        assertTrue(evaluator.evaluateCondition("$trigger.amount >= 75000.50", context));
        assertFalse(evaluator.evaluateCondition("$trigger.amount < 10000", context));
        assertTrue(evaluator.evaluateCondition("$node['calc'].taxRate < 0.20", context));
    }

    @Test
    @DisplayName("Should evaluate string equality and inequality")
    void testStringEquality() {
        assertTrue(evaluator.evaluateCondition("$trigger.status == 'APPROVED'", context));
        assertTrue(evaluator.evaluateCondition("$trigger.status != 'REJECTED'", context));
        assertFalse(evaluator.evaluateCondition("$trigger.status == 'PENDING'", context));
    }

    @Test
    @DisplayName("Should evaluate compound logical conditions with AND (&&) and OR (||)")
    void testCompoundLogicalConditions() {
        assertTrue(evaluator.evaluateCondition("$trigger.status == 'APPROVED' && $trigger.amount > 50000", context));
        assertFalse(evaluator.evaluateCondition("$trigger.status == 'REJECTED' && $trigger.amount > 50000", context));
        assertTrue(evaluator.evaluateCondition("$trigger.status == 'REJECTED' || $trigger.amount > 50000", context));
        assertFalse(evaluator.evaluateCondition("$trigger.status == 'REJECTED' || $trigger.amount < 1000", context));
    }

    @Test
    @DisplayName("Should navigate array indices safely")
    void testArrayNavigation() {
        Object sku0 = evaluator.evaluateExpression("$node['query'].items[0].sku", context);
        assertEquals("RAW-STEEL-01", sku0);

        Object qty1 = evaluator.evaluateExpression("$node['query'].items[1].qty", context);
        assertEquals(100, qty1);

        assertTrue(evaluator.evaluateCondition("$node['query'].items[0].qty == 50", context));
        assertTrue(evaluator.evaluateCondition("$node['query'].items[1].qty > 50", context));
    }

    @Test
    @DisplayName("Should reject and neutralize Java reflection, ClassLoader, and Runtime execution attempts")
    void testSecuritySandboxBlocksReflection() {
        // Attempting reflection injection
        Object classResult = evaluator.evaluateExpression("$trigger.getClass().getName()", context);
        assertNull(classResult, "Arbitrary method invocations like getClass() must be ignored and return null");

        Object runtimeExecResult = evaluator.evaluateExpression("java.lang.Runtime.getRuntime().exec('calc')", context);
        assertNull(runtimeExecResult, "Arbitrary class loading must return null");

        Object systemResult = evaluator.evaluateExpression("System.exit(0)", context);
        assertNull(systemResult, "System methods must return null");
    }

    @Test
    @DisplayName("Should handle missing or null paths gracefully without throwing NullPointerException")
    void testMissingPathGracefulHandling() {
        Object missingNode = evaluator.evaluateExpression("$node['nonExistent'].foo.bar", context);
        assertNull(missingNode);

        String template = "Hello {{ $node['unknown'].name }} World";
        String interpolated = evaluator.interpolateTemplate(template, context);
        assertEquals("Hello  World", interpolated);
    }

    @Test
    @DisplayName("Should evaluate safe arithmetic (+, -, *, /) and operator precedence in templates and conditions")
    void testSafeArithmeticEvaluation() {
        assertEquals("88500.59", evaluator.interpolateTemplate("{{ $trigger.amount * 1.18 }}", context));
        assertEquals("80240", evaluator.interpolateTemplate("{{ $node['calc'].subtotal + $node['calc'].taxAmount }}", context));
        assertEquals("20", evaluator.interpolateTemplate("{{ 10 + 5 * 2 }}", context));
        assertEquals("30", evaluator.interpolateTemplate("{{ (10 + 5) * 2 }}", context));
        assertEquals("250", evaluator.interpolateTemplate("{{ ($node['query'].items[1].qty * 5) / 2 }}", context));
        assertTrue(evaluator.evaluateCondition("$trigger.amount * 1.18 > 85000", context));
        assertNull(evaluator.evaluateExpression("$trigger.amount / 0", context));
    }
}
