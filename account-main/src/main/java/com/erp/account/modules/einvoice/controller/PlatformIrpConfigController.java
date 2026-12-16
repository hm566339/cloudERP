package com.erp.account.modules.einvoice.controller;

import com.erp.account.common.dto.response.ApiResponse;
import com.erp.account.modules.einvoice.dto.*;
import com.erp.account.modules.einvoice.entity.PlatformIrpConfigAuditLog;
import com.erp.account.modules.einvoice.service.PlatformIrpConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({
        "/api/v1/admin/einvoice/iris/platform-config",
        "/api/account/v1/admin/einvoice/iris/platform-config"
})
@RequiredArgsConstructor
@Tag(name = "Platform IRIS IRP Admin API", description = "System Admin-only endpoints for managing platform IRIS API Integrator configuration")
public class PlatformIrpConfigController {

    private final PlatformIrpConfigService platformIrpConfigService;

    @Operation(summary = "Get masked platform IRIS configuration for SANDBOX or PRODUCTION (System Admin only)")
    @GetMapping("/{environment}")
    public ResponseEntity<ApiResponse<PlatformIrpConfigResponseDto>> getConfig(@PathVariable String environment) {
        PlatformIrpConfigResponseDto dto = platformIrpConfigService.getConfig(environment);
        return ResponseEntity.ok(ApiResponse.success(dto, "Platform IRIS configuration retrieved successfully"));
    }

    @Operation(summary = "Create or update platform IRIS configuration (System Admin only)")
    @PutMapping("/{environment}")
    public ResponseEntity<ApiResponse<PlatformIrpConfigResponseDto>> saveOrUpdateConfig(
            @PathVariable String environment,
            @Valid @RequestBody PlatformIrpConfigRequestDto request) {
        PlatformIrpConfigResponseDto dto = platformIrpConfigService.saveOrUpdateConfig(environment, request);
        return ResponseEntity.ok(ApiResponse.success(dto, "Platform IRIS configuration saved successfully"));
    }

    @Operation(summary = "Rotate or re-encrypt platform IRIS credentials (System Admin only)")
    @PostMapping("/{environment}/rotate")
    public ResponseEntity<ApiResponse<PlatformIrpConfigResponseDto>> rotateCredentials(
            @PathVariable String environment,
            @RequestBody(required = false) PlatformIrpRotateRequestDto request) {
        PlatformIrpConfigResponseDto dto = platformIrpConfigService.rotateCredentials(environment, request);
        return ResponseEntity.ok(ApiResponse.success(dto, "Platform IRIS credentials rotated successfully"));
    }

    @Operation(summary = "Update platform IRIS approval status with verified approval record (System Admin only)")
    @PostMapping("/{environment}/approval")
    public ResponseEntity<ApiResponse<PlatformIrpConfigResponseDto>> updateApprovalStatus(
            @PathVariable String environment,
            @Valid @RequestBody PlatformIrpApprovalRequestDto request) {
        PlatformIrpConfigResponseDto dto = platformIrpConfigService.updateApprovalStatus(environment, request);
        return ResponseEntity.ok(ApiResponse.success(dto, "Platform IRIS approval status updated successfully"));
    }

    @Operation(summary = "Get sanitized audit logs for platform IRIS configuration (System Admin only)")
    @GetMapping("/{environment}/audit-logs")
    public ResponseEntity<ApiResponse<List<PlatformIrpConfigAuditLog>>> getAuditLogs(@PathVariable String environment) {
        List<PlatformIrpConfigAuditLog> logs = platformIrpConfigService.getAuditLogs(environment);
        return ResponseEntity.ok(ApiResponse.success(logs, "Platform IRIS audit logs retrieved successfully"));
    }
}
