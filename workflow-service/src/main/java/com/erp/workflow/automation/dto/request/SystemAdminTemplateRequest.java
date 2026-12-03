package com.erp.workflow.automation.dto.request;

import com.erp.workflow.automation.enums.AutomationTriggerType;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SystemAdminTemplateRequest {

    @Size(max = 255, message = "Template name must not exceed 255 characters")
    private String name;

    @Size(max = 128, message = "templateKey must not exceed 128 characters")
    private String templateKey;

    @Size(max = 100, message = "folderName must not exceed 100 characters")
    private String folderName;

    private UUID folderId;

    private String description;

    private AutomationTriggerType triggerType;

    @JsonDeserialize(using = RawJsonStringDeserializer.class)
    private String triggerConfig;

    @JsonDeserialize(using = RawJsonStringDeserializer.class)
    private String draftGraph;

    @JsonAlias({"active", "isDefault", "defaultTemplate"})
    private Boolean isActive;
}
