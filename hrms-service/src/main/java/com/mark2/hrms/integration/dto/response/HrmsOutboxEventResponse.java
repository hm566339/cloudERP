package com.mark2.hrms.integration.dto.response;

import com.mark2.hrms.common.enums.OutboxStatus;
import lombok.*;
import tools.jackson.databind.JsonNode;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class HrmsOutboxEventResponse {
    private UUID id;
    private UUID companyId;
    private String aggregateType;
    private UUID aggregateId;
    private String eventType;
    private Integer eventVersion;
    private String partitionKey;
    private String idempotencyKey;
    private String correlationId;
    private JsonNode payload;
    private OutboxStatus status;
    private Integer retryCount;
    private OffsetDateTime nextRetryAt;
    private String errorMessage;
    private OffsetDateTime createdAt;
    private OffsetDateTime processedAt;
}
