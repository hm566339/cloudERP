package com.mark2.hrms.attendance.dto.request;

import com.mark2.hrms.common.enums.PunchType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import tools.jackson.databind.JsonNode;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class BiometricDeviceLogRequest {
    @NotNull private UUID deviceId;
    private UUID syncHistoryId;
    private UUID employeeId;
    private UUID punchId;
    @NotBlank @Size(max = 80) private String biometricUserId;
    @NotNull private OffsetDateTime punchTime;
    private PunchType punchType;
    @Size(max = 80) private String offlineBatchId;
    @NotBlank @Size(max = 128) private String idempotencyKey;
    @Size(max = 30) private String processingStatus;
    private JsonNode rawPayload;
    private String errorMessage;
}
