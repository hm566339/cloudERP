package com.erp.crm.modules.setting.controller;

import com.erp.crm.common.dto.request.ApiRequest;
import com.erp.crm.common.dto.response.ApiResponse;
import com.erp.crm.modules.setting.dto.SystemCrmDefaultConfigDto;
import com.erp.crm.modules.setting.dto.SystemCrmSyncSummaryDto;
import com.erp.crm.modules.setting.service.CrmSettingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * SystemAdmin Controller for Global CRM Onboarding Defaults & Starter Automation Templates.
 */
@RestController
@RequestMapping({"/api/crm/admin/defaults", "/api/admin/crm/defaults"})
@PreAuthorize("hasAnyRole('SYSTEM_ADMIN', 'SYSTEMADMIN', 'SUPER_ADMIN', 'SUPERADMIN', 'PLATFORM_ADMIN', 'ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Admin CRM Defaults", description = "SystemAdmin APIs for Global CRM Onboarding Defaults & Starter Automation Templates")
public class AdminCrmDefaultsController {

    private final CrmSettingService settingService;

    @GetMapping
    @Operation(summary = "SystemAdmin: Get Global CRM Onboarding Defaults & Starter Templates")
    public ResponseEntity<ApiResponse<SystemCrmDefaultConfigDto>> getSystemDefaults() {
        return ResponseEntity.ok(ApiResponse.success(settingService.getSystemDefaults()));
    }

    @PutMapping
    @Operation(summary = "SystemAdmin: Update Global CRM Onboarding Defaults & Starter Templates")
    public ResponseEntity<ApiResponse<SystemCrmDefaultConfigDto>> updateSystemDefaults(
            @RequestBody ApiRequest<SystemCrmDefaultConfigDto> request) {
        SystemCrmDefaultConfigDto data = request != null && request.getData() != null
                ? request.getData()
                : new SystemCrmDefaultConfigDto();
        SystemCrmDefaultConfigDto updated = settingService.updateSystemDefaults(data);
        return ResponseEntity.ok(ApiResponse.success(updated, "Global CRM defaults updated successfully"));
    }

    @PostMapping("/sync-all")
    @Operation(summary = "SystemAdmin: Sync Global CRM Defaults & Starter Templates to All Companies")
    public ResponseEntity<ApiResponse<SystemCrmSyncSummaryDto>> syncAllCompanies() {
        SystemCrmSyncSummaryDto summary = settingService.syncGlobalDefaultsToAllCompanies();
        return ResponseEntity.ok(ApiResponse.success(summary, "Global CRM defaults synced to all companies"));
    }
}
