package com.erp.workflow.automation.controller;

import com.erp.workflow.automation.debugger.AutomationExecutionBroadcaster;
import com.erp.workflow.automation.dto.request.TriggerAutomationExecutionRequest;
import com.erp.workflow.automation.dto.response.AutomationExecutionResponse;
import com.erp.workflow.automation.dto.response.AutomationStepExecutionResponse;
import com.erp.workflow.automation.engine.runtime.DurableExecutionCoordinator;
import com.erp.workflow.automation.enums.AutomationExecutionStatus;
import com.erp.workflow.automation.service.AutomationExecutionHistoryService;
import com.erp.workflow.common.dto.ApiRequest;
import com.erp.workflow.common.dto.ApiResponse;
import com.erp.workflow.exception.UnauthorizedWorkflowActionException;
import com.erp.workflow.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/workflow/automation/executions")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Automation Executions", description = "Track, inspect, and trigger workflow execution runs")
public class AutomationExecutionHistoryController {

    private final AutomationExecutionHistoryService executionService;
    private final AutomationExecutionBroadcaster broadcaster;

    @Autowired(required = false)
    private DurableExecutionCoordinator executionCoordinator;

    public void setExecutionCoordinator(DurableExecutionCoordinator executionCoordinator) {
        this.executionCoordinator = executionCoordinator;
    }

    private UUID resolveCompanyId(UUID requestCompanyId) {
        boolean isSystemAdmin = SecurityUtils.hasRole("SYSTEM_ADMIN");
        if (isSystemAdmin && requestCompanyId != null) {
            return requestCompanyId;
        }
        Optional<UUID> currentCompany = SecurityUtils.getCurrentCompanyId();
        if (currentCompany.isPresent()) {
            if (requestCompanyId != null && !requestCompanyId.equals(currentCompany.get())) {
                throw new UnauthorizedWorkflowActionException("Cross-tenant access forbidden");
            }
            return currentCompany.get();
        }
        return requestCompanyId;
    }

    private UUID resolveUserId() {
        return SecurityUtils.getCurrentUserId().orElseThrow(() -> new UnauthorizedWorkflowActionException("User identity required"));
    }

    private String resolveUsername() {
        return SecurityUtils.getCurrentUsername() != null ? SecurityUtils.getCurrentUsername() : "system";
    }

    @PostMapping("/trigger/{workflowId}")
    @Operation(summary = "Trigger a manual execution or canvas test run for an automation workflow")
    public ResponseEntity<ApiResponse<AutomationExecutionResponse>> triggerExecution(
            @PathVariable UUID workflowId,
            @RequestBody(required = false) ApiRequest<TriggerAutomationExecutionRequest> request,
            @RequestParam(required = false) UUID companyId) {
        UUID effectiveCompanyId = resolveCompanyId(companyId);
        if (effectiveCompanyId == null) {
            throw new UnauthorizedWorkflowActionException("Company context is required");
        }
        TriggerAutomationExecutionRequest data = (request != null && request.getData() != null)
                ? request.getData()
                : new TriggerAutomationExecutionRequest();
        AutomationExecutionResponse response = executionService.triggerExecution(workflowId, effectiveCompanyId, data, resolveUserId(), resolveUsername());

        if (executionCoordinator != null
                && response != null
                && response.getId() != null
                && response.getStatus() == AutomationExecutionStatus.QUEUED) {
            try {
                executionCoordinator.executeRun(response.getId(), effectiveCompanyId);
                response = executionService.getExecution(response.getId(), effectiveCompanyId);
            } catch (Exception ex) {
                log.error("Failed to execute triggered workflow run {}: {}", response.getId(), ex.getMessage(), ex);
            }
        }

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.success(response, "Execution triggered successfully"));
    }

    @GetMapping
    @Operation(summary = "List workflow execution history with pagination and status filters")
    public ResponseEntity<ApiResponse<Page<AutomationExecutionResponse>>> listExecutions(
            @RequestParam(required = false) UUID workflowId,
            @RequestParam(required = false) AutomationExecutionStatus status,
            @RequestParam(required = false) UUID companyId,
            Pageable pageable) {
        UUID effectiveCompanyId = resolveCompanyId(companyId);
        if (effectiveCompanyId == null) {
            throw new UnauthorizedWorkflowActionException("Company context is required");
        }
        Page<AutomationExecutionResponse> page = executionService.listExecutions(effectiveCompanyId, workflowId, status, pageable);
        return ResponseEntity.ok(ApiResponse.success(page));
    }

    @GetMapping("/{executionId}")
    @Operation(summary = "Get detailed execution metadata and runtime context")
    public ResponseEntity<ApiResponse<AutomationExecutionResponse>> getExecution(
            @PathVariable UUID executionId,
            @RequestParam(required = false) UUID companyId) {
        UUID effectiveCompanyId = resolveCompanyId(companyId);
        AutomationExecutionResponse response = executionService.getExecution(executionId, effectiveCompanyId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/{executionId}/steps")
    @Operation(summary = "Get step-by-step node execution traces, inputs, and outputs")
    public ResponseEntity<ApiResponse<List<AutomationStepExecutionResponse>>> getStepExecutions(
            @PathVariable UUID executionId,
            @RequestParam(required = false) UUID companyId) {
        UUID effectiveCompanyId = resolveCompanyId(companyId);
        List<AutomationStepExecutionResponse> steps = executionService.getStepExecutions(executionId, effectiveCompanyId);
        return ResponseEntity.ok(ApiResponse.success(steps));
    }

    @PostMapping("/{executionId}/cancel")
    @Operation(summary = "Cancel an in-progress or queued execution run")
    public ResponseEntity<ApiResponse<AutomationExecutionResponse>> cancelExecution(
            @PathVariable UUID executionId,
            @RequestParam(required = false) UUID companyId) {
        UUID effectiveCompanyId = resolveCompanyId(companyId);
        AutomationExecutionResponse response = executionService.cancelExecution(executionId, effectiveCompanyId, resolveUserId(), resolveUsername());
        return ResponseEntity.ok(ApiResponse.success(response, "Execution cancelled"));
    }

    @GetMapping(value = "/{executionId}/live", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "Subscribe to live real-time execution trace stream via Server-Sent Events (SSE)")
    public SseEmitter subscribeLiveExecution(
            @PathVariable UUID executionId,
            @RequestParam(required = false) UUID companyId) {
        UUID effectiveCompanyId = resolveCompanyId(companyId);
        if (effectiveCompanyId == null) {
            throw new UnauthorizedWorkflowActionException("Company context is required");
        }
        return broadcaster.registerSseSubscriber(effectiveCompanyId, executionId);
    }
}
