package com.mark2.hrms.attendance.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class BiometricSyncHistoryRequest {
    @NotNull private UUID deviceId;
    @NotBlank @Size(max = 30) private String syncMode;
    private OffsetDateTime startedAt;
    private OffsetDateTime completedAt;
    @Min(0) private Integer recordsReceived;
    @Min(0) private Integer recordsProcessed;
    @Min(0) private Integer duplicatesIgnored;
    @Min(0) private Integer recordsFailed;
    @Size(max = 30) private String status;
    private String errorSummary;
}
