package com.erp.workflow.automation.dto.response;

import com.erp.workflow.automation.enums.AutomationTriggerType;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AutomationWorkflowVersionResponse {

    private UUID id;
    private UUID workflowId;
    private UUID companyId;
    private Integer versionNumber;
    private String publishedGraph;
    private AutomationTriggerType triggerType;
    private String triggerConfig;
    private String changeSummary;
    private UUID publishedBy;
    private String publishedByUsername;
    private LocalDateTime publishedAt;
}
