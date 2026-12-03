package com.erp.workflow.automation.dto.response;

import com.erp.workflow.automation.enums.AutomationTriggerType;
import com.erp.workflow.automation.enums.AutomationWorkflowStatus;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AutomationWorkflowResponse {

    private UUID id;
    private UUID companyId;
    private String name;
    private String description;
    private AutomationWorkflowStatus status;
    private AutomationTriggerType triggerType;
    private String triggerConfig;
    private String draftGraph;
    private Integer publishedVersion;
    private Long version;
    private boolean isSystemTemplate;
    private String templateKey;
    private UUID sourceTemplateId;
    private String folderName;
    private UUID folderId;
    private boolean systemDefault;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private UUID createdBy;
    private String createdByUsername;
    private UUID updatedBy;
    private String updatedByUsername;
}
