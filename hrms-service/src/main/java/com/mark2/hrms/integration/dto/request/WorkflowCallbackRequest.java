package com.mark2.hrms.integration.dto.request;

import com.mark2.hrms.common.enums.ApprovalStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class WorkflowCallbackRequest {
    @NotNull private UUID workflowTransactionId;
    @NotBlank @Size(max = 60) private String entityType;
    @NotNull private UUID entityId;
    @NotBlank @Size(max = 40) private String workflowStatus;
    @NotNull private ApprovalStatus approvalStatus;
    private UUID actorUserId;
    private String remarks;
    @Size(max = 64) private String correlationId;
    @NotBlank @Size(max = 128) private String idempotencyKey;
}
