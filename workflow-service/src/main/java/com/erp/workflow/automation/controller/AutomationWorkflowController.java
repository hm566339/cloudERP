package com.erp.workflow.automation.controller;

import com.erp.workflow.automation.dto.request.CreateAutomationFolderRequest;
import com.erp.workflow.automation.dto.request.CreateAutomationWorkflowRequest;
import com.erp.workflow.automation.dto.request.PublishAutomationWorkflowRequest;
import com.erp.workflow.automation.dto.request.PublishDomainEventRequest;
import com.erp.workflow.automation.dto.request.UpdateAutomationWorkflowDraftRequest;
import com.erp.workflow.automation.dto.request.UpdateWorkflowFolderRequest;
import com.erp.workflow.automation.dto.response.AutomationExecutionResponse;
import com.erp.workflow.automation.dto.response.AutomationValidationResult;
import com.erp.workflow.automation.dto.response.AutomationWorkflowResponse;
import com.erp.workflow.automation.dto.response.AutomationWorkflowVersionResponse;
import com.erp.workflow.automation.enums.AutomationWorkflowStatus;
import com.erp.workflow.automation.service.AutomationFolderService;
import com.erp.workflow.automation.service.AutomationWorkflowService;
import com.erp.workflow.automation.service.SystemAdminAutomationTemplateService;
import com.erp.workflow.common.dto.ApiRequest;
import com.erp.workflow.common.dto.ApiResponse;
import com.erp.workflow.exception.UnauthorizedWorkflowActionException;
import com.erp.workflow.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping({"/api/v1/workflow/automation/workflows", "/api/v1/workflow/automation"})
@RequiredArgsConstructor
@Tag(name = "Automation Workflows", description = "Visual Workflow Automation Engine CRUD, Drafts, and Publishing")
public class AutomationWorkflowController {

    private final AutomationWorkflowService workflowService;

    @Autowired(required = false)
    private SystemAdminAutomationTemplateService systemAdminTemplateService;

    @Autowired(required = false)
    private AutomationFolderService folderService;

    public void setFolderService(AutomationFolderService folderService) {
        this.folderService = folderService;
    }

    @PostMapping("/provision-defaults")
    @Operation(summary = "Idempotently provision missing active SystemAdmin default workflows for a company")
    public ResponseEntity<ApiResponse<Integer>> provisionCompanyDefaults(
            @RequestHeader(value = "X-Company-Id", required = false) UUID headerCompanyId,
            @RequestParam(required = false) UUID companyId) {
        UUID effectiveCompanyId = resolveCompanyId(companyId != null ? companyId : headerCompanyId);
        if (effectiveCompanyId == null) {
            throw new UnauthorizedWorkflowActionException("Company context is required");
        }
        int provisioned = systemAdminTemplateService != null
                ? systemAdminTemplateService.provisionDefaultWorkflowsForCompany(effectiveCompanyId)
                : 0;
        return ResponseEntity.ok(ApiResponse.success(provisioned,
                "Provisioned " + provisioned + " default workflow(s) for company"));
    }

    private UUID resolveCompanyId(UUID requestCompanyId) {
        boolean isSystemAdmin = SecurityUtils.hasRole("SYSTEM_ADMIN");
        if (isSystemAdmin && requestCompanyId != null) {
            return requestCompanyId;
        }
        java.util.Optional<UUID> currentCompany = SecurityUtils.getCurrentCompanyId();
        if (currentCompany.isPresent()) {
            if (requestCompanyId != null && !requestCompanyId.equals(currentCompany.get())) {
                throw new UnauthorizedWorkflowActionException("Cross-tenant access forbidden");
            }
            return currentCompany.get();
        }
        return requestCompanyId;
    }

    private UUID resolveUserId() {
        return resolveUserId(true);
    }

    private UUID resolveUserId(boolean required) {
        if (!required) {
            return SecurityUtils.getCurrentUserId().orElse(UUID.fromString("00000000-0000-0000-0000-000000000000"));
        }
        return SecurityUtils.getCurrentUserId().orElseThrow(() -> new UnauthorizedWorkflowActionException("User identity required"));
    }

    private String resolveUsername() {
        return SecurityUtils.getCurrentUsername() != null ? SecurityUtils.getCurrentUsername() : "system";
    }

    @PostMapping("/events/publish")
    @Operation(summary = "Publish a domain event to trigger matching active automation workflows")
    public ResponseEntity<ApiResponse<List<AutomationExecutionResponse>>> publishDomainEvent(
            @Valid @RequestBody ApiRequest<PublishDomainEventRequest> request,
            @RequestHeader(value = "X-Company-Id", required = false) UUID headerCompanyId,
            @RequestParam(required = false) UUID companyId) {
        UUID effectiveCompanyId = resolveCompanyId(companyId != null ? companyId : headerCompanyId);
        if (effectiveCompanyId == null) {
            throw new UnauthorizedWorkflowActionException("Company context is required");
        }
        PublishDomainEventRequest data = request.getData();
        List<AutomationExecutionResponse> executions = workflowService.triggerWorkflowsByEvent(
                effectiveCompanyId, data, resolveUserId(false), resolveUsername());
        return ResponseEntity.ok(ApiResponse.success(executions, "Processed domain event; triggered " + executions.size() + " workflow execution(s)"));
    }

    @PostMapping
    @Operation(summary = "Create a new automation workflow draft")
    public ResponseEntity<ApiResponse<AutomationWorkflowResponse>> createWorkflow(
            @Valid @RequestBody ApiRequest<CreateAutomationWorkflowRequest> request,
            @RequestParam(required = false) UUID companyId) {
        CreateAutomationWorkflowRequest data = request.getData();
        UUID effectiveCompanyId = resolveCompanyId(companyId != null ? companyId : (data != null ? data.getCompanyId() : null));
        if (effectiveCompanyId == null) {
            throw new UnauthorizedWorkflowActionException("Company context is required");
        }
        AutomationWorkflowResponse response = workflowService.createWorkflow(data, effectiveCompanyId, resolveUserId(), resolveUsername());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response, "Automation workflow created successfully"));
    }

    @GetMapping
    @Operation(summary = "List automation workflows with pagination, status filter and search")
    public ResponseEntity<ApiResponse<Page<AutomationWorkflowResponse>>> listWorkflows(
            @RequestParam(required = false) AutomationWorkflowStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) UUID companyId,
            Pageable pageable) {
        UUID effectiveCompanyId = resolveCompanyId(companyId);
        if (effectiveCompanyId == null) {
            throw new UnauthorizedWorkflowActionException("Company context is required");
        }
        Page<AutomationWorkflowResponse> page = workflowService.listWorkflows(effectiveCompanyId, status, search, pageable);
        return ResponseEntity.ok(ApiResponse.success(page));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get automation workflow details and current draft graph")
    public ResponseEntity<ApiResponse<AutomationWorkflowResponse>> getWorkflow(
            @PathVariable UUID id,
            @RequestParam(required = false) UUID companyId) {
        UUID effectiveCompanyId = resolveCompanyId(companyId);
        AutomationWorkflowResponse response = workflowService.getWorkflow(id, effectiveCompanyId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PutMapping(path = {"/{id}", "/{id}/draft"})
    @Operation(summary = "Update automation workflow metadata and draft graph")
    public ResponseEntity<ApiResponse<AutomationWorkflowResponse>> updateDraft(
            @PathVariable UUID id,
            @Valid @RequestBody ApiRequest<UpdateAutomationWorkflowDraftRequest> request,
            @RequestParam(required = false) UUID companyId) {
        UUID effectiveCompanyId = resolveCompanyId(companyId);
        AutomationWorkflowResponse response = workflowService.updateDraft(id, effectiveCompanyId, request.getData(), resolveUserId(), resolveUsername());
        return ResponseEntity.ok(ApiResponse.success(response, "Draft updated successfully"));
    }

    @RequestMapping(value = "/{id}/validate", method = {RequestMethod.GET, RequestMethod.POST})
    @Operation(summary = "Validate draft workflow graph structure and syntax")
    public ResponseEntity<ApiResponse<AutomationValidationResult>> validateWorkflow(
            @PathVariable UUID id,
            @RequestParam(required = false) UUID companyId) {
        UUID effectiveCompanyId = resolveCompanyId(companyId);
        AutomationValidationResult result = workflowService.validateWorkflow(id, effectiveCompanyId);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/{id}/publish")
    @Operation(summary = "Publish draft graph as immutable published version")
    public ResponseEntity<ApiResponse<AutomationWorkflowResponse>> publishWorkflow(
            @PathVariable UUID id,
            @RequestBody(required = false) ApiRequest<PublishAutomationWorkflowRequest> request,
            @RequestParam(required = false) UUID companyId) {
        UUID effectiveCompanyId = resolveCompanyId(companyId);
        PublishAutomationWorkflowRequest data = (request != null && request.getData() != null)
                ? request.getData()
                : new PublishAutomationWorkflowRequest();
        AutomationWorkflowResponse response = workflowService.publishWorkflow(id, effectiveCompanyId, data, resolveUserId(), resolveUsername());
        return ResponseEntity.ok(ApiResponse.success(response, "Workflow published successfully"));
    }

    @PostMapping("/{id}/toggle-active")
    @Operation(summary = "Toggle workflow active status")
    public ResponseEntity<ApiResponse<AutomationWorkflowResponse>> toggleActive(
            @PathVariable UUID id,
            @RequestParam(required = false) UUID companyId) {
        UUID effectiveCompanyId = resolveCompanyId(companyId);
        AutomationWorkflowResponse response = workflowService.toggleActive(id, effectiveCompanyId, resolveUserId(), resolveUsername());
        return ResponseEntity.ok(ApiResponse.success(response, "Workflow status updated"));
    }

    @PostMapping("/{id}/duplicate")
    @Operation(summary = "Duplicate an existing workflow")
    public ResponseEntity<ApiResponse<AutomationWorkflowResponse>> duplicateWorkflow(
            @PathVariable UUID id,
            @RequestParam(required = false) String newName,
            @RequestParam(required = false) UUID companyId) {
        UUID effectiveCompanyId = resolveCompanyId(companyId);
        AutomationWorkflowResponse response = workflowService.duplicateWorkflow(id, effectiveCompanyId, newName, resolveUserId(), resolveUsername());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response, "Workflow duplicated successfully"));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Archive an automation workflow")
    public ResponseEntity<ApiResponse<AutomationWorkflowResponse>> archiveWorkflow(
            @PathVariable UUID id,
            @RequestParam(required = false) UUID companyId) {
        UUID effectiveCompanyId = resolveCompanyId(companyId);
        AutomationWorkflowResponse response = workflowService.archiveWorkflow(id, effectiveCompanyId, resolveUserId(), resolveUsername());
        return ResponseEntity.ok(ApiResponse.success(response, "Workflow archived successfully"));
    }

    @GetMapping("/{id}/versions")
    @Operation(summary = "List published versions of a workflow")
    public ResponseEntity<ApiResponse<Page<AutomationWorkflowVersionResponse>>> getWorkflowVersions(
            @PathVariable UUID id,
            @RequestParam(required = false) UUID companyId,
            Pageable pageable) {
        UUID effectiveCompanyId = resolveCompanyId(companyId);
        Page<AutomationWorkflowVersionResponse> page = workflowService.getWorkflowVersions(id, effectiveCompanyId, pageable);
        return ResponseEntity.ok(ApiResponse.success(page));
    }

    @GetMapping("/{id}/versions/{versionNumber}")
    @Operation(summary = "Get a specific published version of a workflow")
    public ResponseEntity<ApiResponse<AutomationWorkflowVersionResponse>> getWorkflowVersion(
            @PathVariable UUID id,
            @PathVariable Integer versionNumber,
            @RequestParam(required = false) UUID companyId) {
        UUID effectiveCompanyId = resolveCompanyId(companyId);
        AutomationWorkflowVersionResponse response = workflowService.getWorkflowVersion(id, versionNumber, effectiveCompanyId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/{id}/rollback")
    @Operation(summary = "Rollback draft graph to a historical published version")
    public ResponseEntity<ApiResponse<AutomationWorkflowResponse>> rollbackWorkflow(
            @PathVariable UUID id,
            @RequestParam Integer versionNumber,
            @RequestParam(required = false) UUID companyId) {
        UUID effectiveCompanyId = resolveCompanyId(companyId);
        AutomationWorkflowResponse response = workflowService.rollbackToVersion(id, versionNumber, effectiveCompanyId, resolveUserId(), resolveUsername());
        return ResponseEntity.ok(ApiResponse.success(response, "Workflow rolled back to version " + versionNumber));
    }

    @PatchMapping("/{id}/folder")
    @Operation(summary = "Assign or move an automation workflow to a company folder")
    public ResponseEntity<ApiResponse<AutomationWorkflowResponse>> updateWorkflowFolder(
            @PathVariable UUID id,
            @Valid @RequestBody ApiRequest<UpdateWorkflowFolderRequest> request,
            @RequestParam(required = false) UUID companyId) {
        UUID effectiveCompanyId = resolveCompanyId(companyId);
        if (effectiveCompanyId == null) {
            throw new UnauthorizedWorkflowActionException("Company context is required");
        }
        String folderName = request != null && request.getData() != null ? request.getData().getFolderName() : null;
        AutomationWorkflowResponse response = workflowService.updateFolder(
                id, effectiveCompanyId, folderName, resolveUserId(), resolveUsername());
        return ResponseEntity.ok(ApiResponse.success(response, "Workflow folder updated"));
    }

    @GetMapping("/folders")
    @Operation(summary = "List core and custom automation folders for the active company")
    public ResponseEntity<ApiResponse<List<String>>> listFolders(
            @RequestHeader(value = "X-Company-Id", required = false) UUID headerCompanyId,
            @RequestParam(required = false) UUID companyId) {
        UUID effectiveCompanyId = resolveCompanyId(companyId != null ? companyId : headerCompanyId);
        if (effectiveCompanyId == null) {
            throw new UnauthorizedWorkflowActionException("Company context is required");
        }
        List<String> folders = folderService != null
                ? folderService.listFolders(effectiveCompanyId)
                : List.of("Sales", "Purchase", "Expenses", "CRM", "General");
        return ResponseEntity.ok(ApiResponse.success(folders));
    }

    @PostMapping("/folders")
    @Operation(summary = "Create a custom automation folder for the active company")
    public ResponseEntity<ApiResponse<String>> createFolder(
            @Valid @RequestBody ApiRequest<CreateAutomationFolderRequest> request,
            @RequestHeader(value = "X-Company-Id", required = false) UUID headerCompanyId,
            @RequestParam(required = false) UUID companyId) {
        UUID effectiveCompanyId = resolveCompanyId(companyId != null ? companyId : headerCompanyId);
        if (effectiveCompanyId == null) {
            throw new UnauthorizedWorkflowActionException("Company context is required");
        }
        String name = request != null && request.getData() != null ? request.getData().getName() : null;
        String created = folderService != null
                ? folderService.createFolder(effectiveCompanyId, name, resolveUserId())
                : (name != null ? name.trim() : null);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(created, "Folder created"));
    }

    @DeleteMapping("/folders/{folderName}")
    @Operation(summary = "Delete a custom automation folder and safely reassign its workflows to General")
    public ResponseEntity<ApiResponse<Integer>> deleteFolder(
            @PathVariable String folderName,
            @RequestHeader(value = "X-Company-Id", required = false) UUID headerCompanyId,
            @RequestParam(required = false) UUID companyId) {
        UUID effectiveCompanyId = resolveCompanyId(companyId != null ? companyId : headerCompanyId);
        if (effectiveCompanyId == null) {
            throw new UnauthorizedWorkflowActionException("Company context is required");
        }
        int reassigned = folderService != null
                ? folderService.deleteFolder(effectiveCompanyId, folderName, resolveUserId(), resolveUsername())
                : 0;
        return ResponseEntity.ok(ApiResponse.success(
                reassigned, "Folder deleted; " + reassigned + " workflow(s) moved to General"));
    }
}
