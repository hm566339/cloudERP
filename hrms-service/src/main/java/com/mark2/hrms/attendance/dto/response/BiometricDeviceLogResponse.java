package com.mark2.hrms.attendance.dto.response;

import com.mark2.hrms.common.enums.PunchType;
import lombok.*;
import tools.jackson.databind.JsonNode;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class BiometricDeviceLogResponse {
    private UUID id;
    private UUID companyId;
    private UUID deviceId;
    private UUID syncHistoryId;
    private UUID employeeId;
    private UUID punchId;
    private String biometricUserId;
    private OffsetDateTime punchTime;
    private PunchType punchType;
    private String offlineBatchId;
    private String idempotencyKey;
    private String processingStatus;
    private JsonNode rawPayload;
    private String errorMessage;
    private OffsetDateTime createdAt;
}
