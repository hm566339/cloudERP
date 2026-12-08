package com.mark2.hrms.integration.dto.response;

import lombok.*;
import tools.jackson.databind.JsonNode;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class HrmsAuditLogResponse {
    private UUID id;
    private UUID companyId;
    private UUID actorUserId;
    private String moduleName;
    private String entityName;
    private UUID entityId;
    private String actionType;
    private JsonNode oldValue;
    private JsonNode newValue;
    private String ipAddress;
    private OffsetDateTime performedAt;
}
