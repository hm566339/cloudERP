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
public class SetTransformHandler implements NodeExecutionHandler {

    private final RestrictedExpressionEvaluator expressionEvaluator;

    @Override
    public String getNodeType() {
        return "transform:set";
    }

    @Override
    @SuppressWarnings("unchecked")
    public NodeExecutionOutput execute(NodeExecutionContext context, Map<String, Object> configuration, Map<String, Object> inputData) {
        Map<String, Object> result = new HashMap<>();

        if (configuration != null) {
            Object valuesObj = configuration.containsKey("values")
                    ? configuration.get("values")
                    : configuration.get("variables");
            if (valuesObj instanceof Map<?, ?> valMap) {
                for (Map.Entry<?, ?> entry : valMap.entrySet()) {
                    String key = String.valueOf(entry.getKey());
                    Object rawVal = entry.getValue();

                    if (rawVal instanceof String strVal) {
                        result.put(key, expressionEvaluator.interpolateTemplate(strVal, context.getFullContext()));
                    } else {
                        result.put(key, rawVal);
                    }
                }
            }
        }

        return NodeExecutionOutput.success(result);
    }
}
