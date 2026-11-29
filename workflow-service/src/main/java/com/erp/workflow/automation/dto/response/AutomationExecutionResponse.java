package com.erp.workflow.automation.dto.response;

import com.erp.workflow.automation.enums.AutomationExecutionStatus;
import com.erp.workflow.automation.enums.AutomationTriggerSource;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AutomationExecutionResponse {

    private UUID id;
    private UUID companyId;
    private UUID workflowId;
    private String workflowName;
    private UUID workflowVersionId;
    private Integer versionNumber;
    private AutomationTriggerSource triggerSource;
    private String idempotencyKey;
    private AutomationExecutionStatus status;
    private String triggerPayload;
    private String contextData;
    private String errorMessage;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private Long durationMs;
}
