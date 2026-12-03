package com.erp.auth_service.dto.platform;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SystemRoleTemplateSyncResultResponse {
    private int templatesEvaluated;
    private int companiesTargeted;
    private int rolesCreated;
    private int hierarchiesUpdated;
    private int permissionsAssigned;
    private int skippedExisting;
}
