package com.erp.auth_service.dto.platform;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SystemRoleTemplateResponse {
    private UUID id;
    private String templateKey;
    private String name;
    private String description;
    private UUID parentTemplateId;
    private String parentTemplateName;
    private boolean isSystemTemplate;
    private boolean isActive;
    private String createdByUsername;
    private List<String> permissionCodes;
    private List<UUID> permissionIds;
    private int permissionCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
