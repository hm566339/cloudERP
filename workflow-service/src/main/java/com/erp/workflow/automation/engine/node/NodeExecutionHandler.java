package com.erp.workflow.automation.engine.node;

import java.util.Map;

public interface NodeExecutionHandler {

    String getNodeType();

    default int getSupportedVersion() {
        return 1;
    }

    NodeExecutionOutput execute(NodeExecutionContext context, Map<String, Object> configuration, Map<String, Object> inputData);
}
