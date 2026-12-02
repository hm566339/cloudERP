package com.erp.workflow.automation.dto.request;

import com.erp.workflow.automation.enums.AutomationTriggerType;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateAutomationWorkflowRequest {

    private UUID companyId;

    @NotBlank(message = "Workflow name is required")
    @Size(max = 255, message = "Workflow name must not exceed 255 characters")
    private String name;

    private String description;

    @Builder.Default
    private AutomationTriggerType triggerType = AutomationTriggerType.MANUAL;

    @JsonDeserialize(using = RawJsonStringDeserializer.class)
    private String triggerConfig;

    @Builder.Default
    @JsonDeserialize(using = RawJsonStringDeserializer.class)
    private String draftGraph = "{\"nodes\":[],\"edges\":[]}";

    @Size(max = 100, message = "Folder name must not exceed 100 characters")
    private String folderName;
}
