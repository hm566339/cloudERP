package com.mark2.hrms.integration.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class NotificationDispatchLogRequest {
    private UUID employeeId;
    private UUID communicationRequestId;
    @NotBlank @Size(max = 80) private String eventType;
    @Size(max = 30) private String channel;
    @NotBlank @Size(max = 128) private String idempotencyKey;
    @Size(max = 64) private String correlationId;
}
