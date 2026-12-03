package com.erp.auth_service.controller.platform;

import com.erp.auth_service.dto.platform.CreateSystemPermissionRequest;
import com.erp.auth_service.dto.response.ResponseWrapper;
import com.erp.auth_service.service.platform.SystemAdminRoleTemplateService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/api/auth/system-admin/permissions", "/api/sso/admin/permissions"})
@RequiredArgsConstructor
public class SystemAdminPermissionController {

    private final SystemAdminRoleTemplateService roleTemplateService;

    @GetMapping
    public ResponseEntity<ResponseWrapper<List<Map<String, Object>>>> listPermissions() {
        return ResponseEntity.ok(ResponseWrapper.success(roleTemplateService.listAvailablePermissions()));
    }

    @PostMapping
    public ResponseEntity<ResponseWrapper<List<Map<String, Object>>>> createPermissions(
            @RequestBody CreateSystemPermissionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ResponseWrapper.success(roleTemplateService.createFeaturePermissions(request)));
    }
}
