package com.erp.auth_service.dto.platform;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SystemRoleTemplateRequest {
    private String templateKey;
    private String name;
    private String description;
    private UUID parentTemplateId;
    private Boolean isActive;
    private List<String> permissionCodes;
    private List<UUID> permissionIds;
}
