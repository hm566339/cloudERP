package com.erp.workflow.automation.engine.node.handlers;

import com.erp.workflow.automation.engine.expression.RestrictedExpressionEvaluator;
import com.erp.workflow.automation.engine.node.NodeExecutionContext;
import com.erp.workflow.automation.engine.node.NodeExecutionHandler;
import com.erp.workflow.automation.engine.node.NodeExecutionOutput;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class IfConditionHandler implements NodeExecutionHandler {

    private final RestrictedExpressionEvaluator expressionEvaluator;

    @Override
    public String getNodeType() {
        return "condition:if";
    }

    @Override
    public NodeExecutionOutput execute(NodeExecutionContext context, Map<String, Object> configuration, Map<String, Object> inputData) {
        String expression = configuration != null ? String.valueOf(configuration.getOrDefault("expression", "")) : "";

        boolean conditionResult = expressionEvaluator.evaluateCondition(expression, context.getFullContext());

        Map<String, Object> output = new HashMap<>();
        output.put("expression", expression);
        output.put("result", conditionResult);
        output.put("branch", conditionResult ? "true" : "false");

        return NodeExecutionOutput.branch(conditionResult ? "true" : "false", output);
    }
}
