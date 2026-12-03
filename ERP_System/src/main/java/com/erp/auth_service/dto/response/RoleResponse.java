package com.erp.auth_service.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class RoleResponse {
    private UUID id;
    private String name;
    private boolean status;
    private UUID parentRoleId;
    private String parentRoleName;
    private List<String> subordinateRoleNames;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}