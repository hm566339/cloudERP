package com.erp.workflow.automation.controller;

import com.erp.workflow.automation.dto.request.SystemAdminTemplateFolderRequest;
import com.erp.workflow.automation.dto.request.SystemAdminTemplateRequest;
import com.erp.workflow.automation.dto.response.AutomationWorkflowResponse;
import com.erp.workflow.automation.dto.response.SystemAdminTemplateFolderResponse;
import com.erp.workflow.automation.dto.response.SystemTemplateSyncResultResponse;
import com.erp.workflow.automation.service.SystemAdminAutomationTemplateService;
import com.erp.workflow.common.dto.ApiRequest;
import com.erp.workflow.common.dto.ApiResponse;
import com.erp.workflow.exception.UnauthorizedWorkflowActionException;
import com.erp.workflow.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping({"/api/workflow/v1/admin/templates", "/api/v1/workflow/admin/templates"})
@RequiredArgsConstructor
@Tag(name = "SystemAdmin Automation Templates", description = "Global default Automation Studio workflow templates managed by SystemAdmin")
public class SystemAdminAutomationTemplateController {

    private final SystemAdminAutomationTemplateService templateService;

    @GetMapping
    @Operation(summary = "List all global SystemAdmin default workflow templates")
    public ResponseEntity<ApiResponse<List<AutomationWorkflowResponse>>> listTemplates() {
        enforceSystemAdmin();
        return ResponseEntity.ok(ApiResponse.success(templateService.listSystemTemplates(), "System templates retrieved"));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a global SystemAdmin default workflow template")
    public ResponseEntity<ApiResponse<AutomationWorkflowResponse>> getTemplate(@PathVariable UUID id) {
        enforceSystemAdmin();
        return ResponseEntity.ok(ApiResponse.success(templateService.getSystemTemplate(id)));
    }

    @PostMapping
    @Operation(summary = "Create a new global SystemAdmin default workflow template")
    public ResponseEntity<ApiResponse<AutomationWorkflowResponse>> createTemplate(
            @Valid @RequestBody ApiRequest<SystemAdminTemplateRequest> request) {
        enforceSystemAdmin();
        SystemAdminTemplateRequest data = request != null ? request.getData() : null;
        AutomationWorkflowResponse created = templateService.createSystemTemplate(data, resolveUserId(), resolveUsername());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(created, "System default workflow template created"));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a global SystemAdmin default workflow template")
    public ResponseEntity<ApiResponse<AutomationWorkflowResponse>> updateTemplate(
            @PathVariable UUID id,
            @Valid @RequestBody ApiRequest<SystemAdminTemplateRequest> request) {
        enforceSystemAdmin();
        SystemAdminTemplateRequest data = request != null ? request.getData() : null;
        AutomationWorkflowResponse updated = templateService.updateSystemTemplate(id, data, resolveUserId(), resolveUsername());
        return ResponseEntity.ok(ApiResponse.success(updated, "System default workflow template updated"));
    }

    @RequestMapping(value = {"/{id}/toggle", "/{id}/toggle-active"}, method = {RequestMethod.POST, RequestMethod.PATCH})
    @Operation(summary = "Toggle active status of a global SystemAdmin default workflow template")
    public ResponseEntity<ApiResponse<AutomationWorkflowResponse>> toggleActive(@PathVariable UUID id) {
        enforceSystemAdmin();
        AutomationWorkflowResponse toggled = templateService.toggleSystemTemplateActive(id, resolveUserId(), resolveUsername());
        return ResponseEntity.ok(ApiResponse.success(toggled, "System default template status toggled"));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Soft-delete a global SystemAdmin default workflow template")
    public ResponseEntity<ApiResponse<Void>> deleteTemplate(@PathVariable UUID id) {
        enforceSystemAdmin();
        templateService.deleteSystemTemplate(id, resolveUserId(), resolveUsername());
        return ResponseEntity.ok(ApiResponse.success(null, "System default template deleted"));
    }

    @PostMapping("/sync-all")
    @Operation(summary = "Idempotently sync missing or updated active system templates to all active companies")
    public ResponseEntity<ApiResponse<SystemTemplateSyncResultResponse>> syncAllCompanies(
            @RequestParam(defaultValue = "false") boolean overwriteExisting) {
        enforceSystemAdmin();
        SystemTemplateSyncResultResponse result = templateService.syncAllCompanies(overwriteExisting);
        return ResponseEntity.ok(ApiResponse.success(result,
                "Synced default workflows to " + result.getCompaniesTargeted() + " company/companies"));
    }

    @PostMapping("/provision-company/{companyId}")
    @Operation(summary = "Provision missing active system default workflows for a newly created company")
    public ResponseEntity<ApiResponse<Integer>> provisionCompany(@PathVariable UUID companyId) {
        enforceSystemAdmin();
        int count = templateService.provisionDefaultWorkflowsForCompany(companyId);
        return ResponseEntity.ok(ApiResponse.success(count, "Provisioned " + count + " default workflow(s)"));
    }

    // ─── SystemAdmin Template Folder Management & Hierarchy ──────────────────

    @GetMapping("/folders")
    @Operation(summary = "List all global SystemAdmin template folders (flat list with hierarchy metadata)")
    public ResponseEntity<ApiResponse<List<SystemAdminTemplateFolderResponse>>> listFolders() {
        enforceSystemAdmin();
        return ResponseEntity.ok(ApiResponse.success(templateService.listTemplateFolders(), "Template folders retrieved"));
    }

    @GetMapping("/folders/tree")
    @Operation(summary = "Get hierarchical tree of global SystemAdmin template folders")
    public ResponseEntity<ApiResponse<List<SystemAdminTemplateFolderResponse>>> getFolderTree() {
        enforceSystemAdmin();
        return ResponseEntity.ok(ApiResponse.success(templateService.getTemplateFolderTree(), "Template folder tree retrieved"));
    }

    @PostMapping("/folders")
    @Operation(summary = "Create a global SystemAdmin template folder (root or nested under parentFolderId)")
    public ResponseEntity<ApiResponse<SystemAdminTemplateFolderResponse>> createFolder(
            @Valid @RequestBody ApiRequest<SystemAdminTemplateFolderRequest> request) {
        enforceSystemAdmin();
        SystemAdminTemplateFolderRequest data = request != null ? request.getData() : null;
        SystemAdminTemplateFolderResponse created = templateService.createTemplateFolder(data, resolveUserId(), resolveUsername());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(created, "Template folder created"));
    }

    @PutMapping("/folders/{folderId}")
    @Operation(summary = "Rename or move a global SystemAdmin template folder")
    public ResponseEntity<ApiResponse<SystemAdminTemplateFolderResponse>> updateFolder(
            @PathVariable UUID folderId,
            @Valid @RequestBody ApiRequest<SystemAdminTemplateFolderRequest> request) {
        enforceSystemAdmin();
        SystemAdminTemplateFolderRequest data = request != null ? request.getData() : null;
        SystemAdminTemplateFolderResponse updated = templateService.updateTemplateFolder(folderId, data, resolveUserId(), resolveUsername());
        return ResponseEntity.ok(ApiResponse.success(updated, "Template folder updated"));
    }

    @DeleteMapping("/folders/{folderId}")
    @Operation(summary = "Delete a custom SystemAdmin template folder and reassign contained templates/subfolders")
    public ResponseEntity<ApiResponse<Void>> deleteFolder(
            @PathVariable UUID folderId,
            @RequestParam(required = false) UUID reassignFolderId) {
        enforceSystemAdmin();
        templateService.deleteTemplateFolder(folderId, reassignFolderId, resolveUserId(), resolveUsername());
        return ResponseEntity.ok(ApiResponse.success(null, "Template folder deleted"));
    }

    private void enforceSystemAdmin() {
        if (!SecurityUtils.isSystemAdmin()) {
            throw new UnauthorizedWorkflowActionException("ROLE_SYSTEM_ADMIN authority required for global workflow template administration");
        }
    }

    private UUID resolveUserId() {
        return SecurityUtils.getCurrentUserId().orElse(null);
    }

    private String resolveUsername() {
        String username = SecurityUtils.getCurrentUsername();
        return username != null ? username : "system-admin";
    }
}
