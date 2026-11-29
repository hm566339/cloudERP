package com.erp.workflow.automation.dto.request;

import com.erp.workflow.automation.enums.AutomationTriggerSource;
import lombok.*;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TriggerAutomationExecutionRequest {

    private UUID workflowVersionId;

    @Builder.Default
    private AutomationTriggerSource triggerSource = AutomationTriggerSource.MANUAL_TEST;

    private String triggerPayload;

    private String idempotencyKey;
}
