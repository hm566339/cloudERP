package com.mark2.hrms.integration.dto.response;

import com.mark2.hrms.common.enums.OutboxStatus;
import lombok.*;
import tools.jackson.databind.JsonNode;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class HrmsInboxEventResponse {
    private UUID id;
    private UUID companyId;
    private String sourceService;
    private String eventType;
    private String idempotencyKey;
    private String correlationId;
    private JsonNode payload;
    private OutboxStatus processingStatus;
    private Integer retryCount;
    private OffsetDateTime nextRetryAt;
    private String errorMessage;
    private OffsetDateTime receivedAt;
    private OffsetDateTime processedAt;
}
