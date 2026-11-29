package com.erp.workflow.automation.engine.node;

import lombok.*;

import java.util.Map;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NodeExecutionContext {

    private UUID executionId;
    private UUID companyId;
    private String nodeId;
    private String nodeType;
    private int version;
    private Map<String, Object> fullContext;
}
