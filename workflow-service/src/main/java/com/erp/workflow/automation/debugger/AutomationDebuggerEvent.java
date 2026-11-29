package com.erp.workflow.automation.debugger;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * Event DTO for live execution debugger updates broadcasted over STOMP/WebSocket and SSE.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AutomationDebuggerEvent {

    @Builder.Default
    private UUID eventId = UUID.randomUUID();

    private String eventType; // EXECUTION_STARTED, NODE_RUNNING, NODE_COMPLETED, NODE_FAILED, BRANCH_EVALUATED, EXECUTION_COMPLETED, EXECUTION_FAILED, EXECUTION_TIMED_OUT
    private UUID companyId;
    private UUID workflowId;
    private UUID executionId;
    private Integer versionNumber;

    private UUID stepId;
    private String nodeId;
    private String nodeType;
    private String nodeName;
    private String status;
    private String selectedBranch;
    private Integer retryCount;
    private Long durationMs;
    private String errorMessage;

    private Map<String, Object> payload;

    @Builder.Default
    private LocalDateTime timestamp = LocalDateTime.now();
}
