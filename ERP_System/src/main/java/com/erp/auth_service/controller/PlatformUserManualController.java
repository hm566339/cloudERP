package com.erp.auth_service.controller;

import com.erp.auth_service.dto.response.ResponseWrapper;
import com.erp.auth_service.dto.user_manual.*;
import com.erp.auth_service.exception.ForbiddenException;
import com.erp.auth_service.security.PlatformSecurityUtil;
import com.erp.auth_service.service.UserManualService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/sso/admin/user-manual")
@RequiredArgsConstructor
public class PlatformUserManualController {

    private final UserManualService userManualService;

    private void assertSystemAdmin() {
        if (!PlatformSecurityUtil.isElevatedAdmin()) {
            throw new ForbiddenException("SystemAdmin privileges required to manage User Manual templates");
        }
    }

    private String actor() {
        String email = PlatformSecurityUtil.getCurrentAdminEmail();
        return email != null ? email : "system-admin";
    }

    @GetMapping("/tree")
    public ResponseEntity<ResponseWrapper<UserManualTreeResponse>> getPlatformTree() {
        assertSystemAdmin();
        return ResponseEntity.ok(ResponseWrapper.success(userManualService.getPlatformTree()));
    }

    @PostMapping("/folders")
    public ResponseEntity<ResponseWrapper<UserManualFolderDto>> createFolder(
            @RequestBody UserManualFolderDto request) {
        assertSystemAdmin();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ResponseWrapper.success(userManualService.createFolder(request, actor())));
    }

    @PutMapping("/folders/{folderId}")
    public ResponseEntity<ResponseWrapper<UserManualFolderDto>> updateFolder(
            @PathVariable UUID folderId,
            @RequestBody UserManualFolderDto request) {
        assertSystemAdmin();
        return ResponseEntity.ok(ResponseWrapper.success(userManualService.updateFolder(folderId, request, actor())));
    }

    @DeleteMapping("/folders/{folderId}")
    public ResponseEntity<ResponseWrapper<Void>> deleteFolder(
            @PathVariable UUID folderId,
            @RequestParam(defaultValue = "false") boolean force) {
        assertSystemAdmin();
        userManualService.deleteFolder(folderId, force);
        return ResponseEntity.ok(ResponseWrapper.success("Manual folder deleted", null));
    }

    @PostMapping("/files")
    public ResponseEntity<ResponseWrapper<UserManualFileDto>> createFile(
            @RequestBody UserManualFileDto request) {
        assertSystemAdmin();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ResponseWrapper.success(userManualService.createFile(request, actor())));
    }

    @PutMapping("/files/{fileId}")
    public ResponseEntity<ResponseWrapper<UserManualFileDto>> updateFile(
            @PathVariable UUID fileId,
            @RequestBody UserManualFileDto request) {
        assertSystemAdmin();
        return ResponseEntity.ok(ResponseWrapper.success(userManualService.updateFile(fileId, request, actor())));
    }

    @DeleteMapping("/files/{fileId}")
    public ResponseEntity<ResponseWrapper<Void>> deleteFile(@PathVariable UUID fileId) {
        assertSystemAdmin();
        userManualService.deleteFile(fileId);
        return ResponseEntity.ok(ResponseWrapper.success("Manual file deleted", null));
    }

    @PostMapping("/sync-all")
    public ResponseEntity<ResponseWrapper<UserManualSyncResultDto>> syncAllCompanies(
            @RequestParam(defaultValue = "false") boolean overwriteExisting) {
        assertSystemAdmin();
        return ResponseEntity.ok(ResponseWrapper.success(
                "User manual synced to all companies",
                userManualService.syncToAllCompanies(overwriteExisting)));
    }
}
