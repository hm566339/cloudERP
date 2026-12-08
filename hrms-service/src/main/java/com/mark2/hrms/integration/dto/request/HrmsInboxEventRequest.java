package com.mark2.hrms.integration.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import tools.jackson.databind.JsonNode;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class HrmsInboxEventRequest {
    @NotBlank @Size(max = 60) private String sourceService;
    @NotBlank @Size(max = 80) private String eventType;
    @NotBlank @Size(max = 128) private String idempotencyKey;
    @Size(max = 64) private String correlationId;
    @NotNull private JsonNode payload;
}
