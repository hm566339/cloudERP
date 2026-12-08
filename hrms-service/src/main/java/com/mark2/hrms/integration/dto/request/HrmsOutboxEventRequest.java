package com.mark2.hrms.integration.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import tools.jackson.databind.JsonNode;

import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class HrmsOutboxEventRequest {
    @NotBlank @Size(max = 60) private String aggregateType;
    @NotNull private UUID aggregateId;
    @NotBlank @Size(max = 80) private String eventType;
    @Min(1) private Integer eventVersion;
    @Size(max = 128) private String partitionKey;
    @NotBlank @Size(max = 128) private String idempotencyKey;
    @Size(max = 64) private String correlationId;
    @NotNull private JsonNode payload;
}
