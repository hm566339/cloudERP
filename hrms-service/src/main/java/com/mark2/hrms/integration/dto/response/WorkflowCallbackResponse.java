package com.mark2.hrms.integration.dto.response;

import com.mark2.hrms.common.enums.ApprovalStatus;
import lombok.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class WorkflowCallbackResponse {
    private UUID workflowTransactionId;
    private String entityType;
    private UUID entityId;
    private String workflowStatus;
    private ApprovalStatus approvalStatus;
    private String correlationId;
    private String idempotencyKey;
    private Boolean accepted;
    private String message;
    private OffsetDateTime processedAt;
}
