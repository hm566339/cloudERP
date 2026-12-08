package com.mark2.hrms.integration.dto.response;

import com.mark2.hrms.common.enums.IntegrationSyncStatus;
import lombok.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class NotificationDispatchLogResponse {
    private UUID id;
    private UUID companyId;
    private UUID employeeId;
    private UUID communicationRequestId;
    private String eventType;
    private String channel;
    private String idempotencyKey;
    private String correlationId;
    private IntegrationSyncStatus dispatchStatus;
    private Integer retryCount;
    private String lastErrorMessage;
    private OffsetDateTime dispatchedAt;
    private OffsetDateTime createdAt;
}
