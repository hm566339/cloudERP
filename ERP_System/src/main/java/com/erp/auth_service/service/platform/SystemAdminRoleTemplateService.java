package com.erp.auth_service.service.platform;

import com.erp.auth_service.dto.platform.CreateSystemPermissionRequest;
import com.erp.auth_service.dto.platform.SystemRoleTemplateRequest;
import com.erp.auth_service.dto.platform.SystemRoleTemplateResponse;
import com.erp.auth_service.dto.platform.SystemRoleTemplateSyncResultResponse;
import com.erp.auth_service.model.Company;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface SystemAdminRoleTemplateService {

    void seedBuiltInRoleTemplatesIfMissing();

    List<SystemRoleTemplateResponse> listTemplates();

    List<Map<String, Object>> listAvailablePermissions();

    List<Map<String, Object>> createFeaturePermissions(CreateSystemPermissionRequest request);

    SystemRoleTemplateResponse createTemplate(SystemRoleTemplateRequest request, String actingUsername);

    SystemRoleTemplateResponse updateTemplate(UUID id, SystemRoleTemplateRequest request);

    SystemRoleTemplateResponse toggleActive(UUID id);

    void deleteTemplate(UUID id);

    void provisionDefaultRolesForCompany(Company company);

    SystemRoleTemplateSyncResultResponse syncAllCompanies();
}
