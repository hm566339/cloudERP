package com.erp.workflow.automation.dto.request;

import com.erp.workflow.automation.enums.AutomationTriggerType;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateAutomationWorkflowDraftRequest {

    @Size(max = 255, message = "Workflow name must not exceed 255 characters")
    private String name;

    private String description;

    private AutomationTriggerType triggerType;

    private String triggerConfig;

    private String draftGraph;
}
