package com.erp.auth_service.dto.user_manual;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserManualSyncResultDto {
    private Integer companiesTargeted;
    private Integer foldersEvaluated;
    private Integer filesEvaluated;
    private Integer foldersProvisioned;
    private Integer filesProvisioned;
    private Integer skippedExisting;
    private LocalDateTime syncedAt;
}
