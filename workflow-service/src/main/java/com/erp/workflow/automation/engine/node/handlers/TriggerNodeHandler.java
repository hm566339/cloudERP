package com.erp.workflow.automation.engine.node.handlers;

import com.erp.workflow.automation.engine.node.NodeExecutionContext;
import com.erp.workflow.automation.engine.node.NodeExecutionHandler;
import com.erp.workflow.automation.engine.node.NodeExecutionOutput;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Component
public class TriggerNodeHandler implements NodeExecutionHandler {

    @Override
    public String getNodeType() {
        return "trigger";
    }

    @Override
    public NodeExecutionOutput execute(NodeExecutionContext context, Map<String, Object> configuration, Map<String, Object> inputData) {
        Map<String, Object> out = new HashMap<>();
        if (inputData != null) {
            out.putAll(inputData);
        }
        return NodeExecutionOutput.success(out);
    }
}
