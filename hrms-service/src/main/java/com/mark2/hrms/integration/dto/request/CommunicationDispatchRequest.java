package com.mark2.hrms.integration.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;
import tools.jackson.databind.JsonNode;

import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class CommunicationDispatchRequest {
    private UUID employeeId;
    @NotBlank @Size(max = 80) private String eventType;
    @NotBlank @Size(max = 30) private String channel;
    @Size(max = 80) private String templateCode;
    @Size(max = 150) private String recipientEmail;
    @Size(max = 30) private String recipientPhone;
    @Size(max = 200) private String subject;
    private JsonNode payload;
    @NotBlank @Size(max = 128) private String idempotencyKey;
    @Size(max = 64) private String correlationId;
}
