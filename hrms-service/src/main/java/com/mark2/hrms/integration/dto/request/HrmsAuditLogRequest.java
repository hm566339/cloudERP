package com.mark2.hrms.integration.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import tools.jackson.databind.JsonNode;

import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class HrmsAuditLogRequest {
    private UUID actorUserId;
    @NotBlank @Size(max = 60) private String moduleName;
    @NotBlank @Size(max = 80) private String entityName;
    @NotNull private UUID entityId;
    @NotBlank @Size(max = 40) private String actionType;
    private JsonNode oldValue;
    private JsonNode newValue;
    @Size(max = 64) private String ipAddress;
}
