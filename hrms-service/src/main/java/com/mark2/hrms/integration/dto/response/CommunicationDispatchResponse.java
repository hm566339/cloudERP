package com.mark2.hrms.integration.dto.response;

import com.mark2.hrms.common.enums.IntegrationSyncStatus;
import lombok.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class CommunicationDispatchResponse {
    private UUID communicationRequestId;
    private UUID employeeId;
    private String eventType;
    private String channel;
    private IntegrationSyncStatus dispatchStatus;
    private String idempotencyKey;
    private String correlationId;
    private String errorMessage;
    private OffsetDateTime dispatchedAt;
}
