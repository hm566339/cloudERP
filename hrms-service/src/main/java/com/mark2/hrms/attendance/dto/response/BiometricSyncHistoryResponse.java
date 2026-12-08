package com.mark2.hrms.attendance.dto.response;

import lombok.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class BiometricSyncHistoryResponse {
    private UUID id;
    private UUID companyId;
    private UUID deviceId;
    private String syncMode;
    private OffsetDateTime startedAt;
    private OffsetDateTime completedAt;
    private Integer recordsReceived;
    private Integer recordsProcessed;
    private Integer duplicatesIgnored;
    private Integer recordsFailed;
    private String status;
    private String errorSummary;
}
