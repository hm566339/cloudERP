package com.erp.workflow.automation.dto.request;

import com.erp.workflow.automation.enums.AutomationTriggerType;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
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

    @JsonDeserialize(using = RawJsonStringDeserializer.class)
    private String triggerConfig;

    @JsonDeserialize(using = RawJsonStringDeserializer.class)
    private String draftGraph;

    @Size(max = 100, message = "Folder name must not exceed 100 characters")
    private String folderName;
}
