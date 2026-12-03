package com.erp.auth_service.dto.platform;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateSystemPermissionRequest {
    private String moduleCode;
    private String featureCode;
    private String featureName;
    private String action;
    private List<String> actions;
    private String permissionCode;
    private String description;
}
