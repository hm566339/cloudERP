package com.erp.workflow.automation.engine.node.handlers;

import com.erp.workflow.automation.engine.node.NodeExecutionContext;
import com.erp.workflow.automation.engine.node.NodeExecutionHandler;
import com.erp.workflow.automation.engine.node.NodeExecutionOutput;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Component
public class DelayNodeHandler implements NodeExecutionHandler {

    @Override
    public String getNodeType() {
        return "delay";
    }

    @Override
    public NodeExecutionOutput execute(NodeExecutionContext context, Map<String, Object> configuration, Map<String, Object> inputData) {
        int seconds = 0;
        if (configuration != null && configuration.containsKey("seconds")) {
            try {
                seconds = Integer.parseInt(String.valueOf(configuration.get("seconds")));
            } catch (Exception ignored) {}
        }

        Map<String, Object> output = new HashMap<>();
        output.put("delaySeconds", seconds);
        output.put("resumedAt", LocalDateTime.now().toString());

        return NodeExecutionOutput.success(output);
    }
}
