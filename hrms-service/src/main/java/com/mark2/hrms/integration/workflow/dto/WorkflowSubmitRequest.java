package com.mark2.hrms.integration.workflow.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class WorkflowSubmitRequest {
    private UUID companyId;
    private String moduleName;
    private String entityType;
    private UUID entityId;
    private String documentType;
    private UUID documentId;
    private String documentNumber;
    private UUID workflowDefinitionId;
    private String callbackUrl;
    private UUID initiatedBy;
    private String initiatedByName;
    private String comments;
    private BigDecimal amount;
    private Map<String, Object> metadata;
}
