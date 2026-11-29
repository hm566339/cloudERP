package com.erp.workflow.automation.dto.response;

import com.erp.workflow.automation.enums.AutomationStepStatus;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AutomationStepExecutionResponse {

    private UUID id;
    private UUID executionId;
    private UUID companyId;
    private String nodeId;
    private String nodeType;
    private String nodeName;
    private AutomationStepStatus status;
    private String inputPayload;
    private String outputPayload;
    private String errorDetails;
    private Integer retryCount;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private Long durationMs;
}
