package com.erp.auth_service.controller.platform;

import com.erp.auth_service.dto.platform.CreateSystemPermissionRequest;
import com.erp.auth_service.dto.platform.SystemRoleTemplateRequest;
import com.erp.auth_service.dto.platform.SystemRoleTemplateResponse;
import com.erp.auth_service.dto.platform.SystemRoleTemplateSyncResultResponse;
import com.erp.auth_service.dto.response.ResponseWrapper;
import com.erp.auth_service.service.platform.SystemAdminRoleTemplateService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping({"/api/sso/admin/role-templates", "/api/auth/system-admin/role-templates"})
@RequiredArgsConstructor
public class SystemAdminRoleTemplateController {

    private final SystemAdminRoleTemplateService roleTemplateService;

    @GetMapping
    public ResponseEntity<ResponseWrapper<List<SystemRoleTemplateResponse>>> listTemplates() {
        return ResponseEntity.ok(ResponseWrapper.success(roleTemplateService.listTemplates()));
    }

    @GetMapping("/permissions")
    public ResponseEntity<ResponseWrapper<List<Map<String, Object>>>> listAvailablePermissions() {
        return ResponseEntity.ok(ResponseWrapper.success(roleTemplateService.listAvailablePermissions()));
    }

    @PostMapping("/permissions")
    public ResponseEntity<ResponseWrapper<List<Map<String, Object>>>> createFeaturePermissions(
            @RequestBody CreateSystemPermissionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ResponseWrapper.success(roleTemplateService.createFeaturePermissions(request)));
    }

    @PostMapping
    public ResponseEntity<ResponseWrapper<SystemRoleTemplateResponse>> createTemplate(
            @RequestBody SystemRoleTemplateRequest request,
            Authentication authentication) {
        String username = authentication != null ? authentication.getName() : "system_admin";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ResponseWrapper.success(roleTemplateService.createTemplate(request, username)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ResponseWrapper<SystemRoleTemplateResponse>> updateTemplate(
            @PathVariable UUID id,
            @RequestBody SystemRoleTemplateRequest request) {
        return ResponseEntity.ok(ResponseWrapper.success(roleTemplateService.updateTemplate(id, request)));
    }

    @PatchMapping("/{id}/toggle-active")
    public ResponseEntity<ResponseWrapper<SystemRoleTemplateResponse>> toggleActive(@PathVariable UUID id) {
        return ResponseEntity.ok(ResponseWrapper.success(roleTemplateService.toggleActive(id)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ResponseWrapper<Void>> deleteTemplate(@PathVariable UUID id) {
        roleTemplateService.deleteTemplate(id);
        return ResponseEntity.ok(ResponseWrapper.success(null));
    }

    @PostMapping("/sync-all")
    public ResponseEntity<ResponseWrapper<SystemRoleTemplateSyncResultResponse>> syncAllCompanies() {
        return ResponseEntity.ok(ResponseWrapper.success(roleTemplateService.syncAllCompanies()));
    }
}
