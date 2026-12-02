package com.erp.workflow.automation.service;

import com.erp.workflow.automation.dto.request.CreateAutomationWorkflowRequest;
import com.erp.workflow.automation.dto.request.PublishAutomationWorkflowRequest;
import com.erp.workflow.automation.dto.request.PublishDomainEventRequest;
import com.erp.workflow.automation.dto.request.UpdateAutomationWorkflowDraftRequest;
import com.erp.workflow.automation.dto.response.AutomationExecutionResponse;
import com.erp.workflow.automation.dto.response.AutomationValidationResult;
import com.erp.workflow.automation.dto.response.AutomationWorkflowResponse;
import com.erp.workflow.automation.dto.response.AutomationWorkflowVersionResponse;
import com.erp.workflow.automation.enums.AutomationWorkflowStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface AutomationWorkflowService {

    AutomationWorkflowResponse createWorkflow(CreateAutomationWorkflowRequest request, UUID companyId, UUID userId, String username);

    AutomationWorkflowResponse getWorkflow(UUID id, UUID companyId);

    Page<AutomationWorkflowResponse> listWorkflows(UUID companyId, AutomationWorkflowStatus status, String search, Pageable pageable);

    AutomationWorkflowResponse updateDraft(UUID id, UUID companyId, UpdateAutomationWorkflowDraftRequest request, UUID userId, String username);

    AutomationWorkflowResponse updateFolder(UUID id, UUID companyId, String folderName, UUID userId, String username);

    AutomationValidationResult validateWorkflow(UUID id, UUID companyId);

    AutomationWorkflowResponse publishWorkflow(UUID id, UUID companyId, PublishAutomationWorkflowRequest request, UUID userId, String username);

    AutomationWorkflowResponse archiveWorkflow(UUID id, UUID companyId, UUID userId, String username);

    AutomationWorkflowResponse toggleActive(UUID id, UUID companyId, UUID userId, String username);

    AutomationWorkflowResponse duplicateWorkflow(UUID id, UUID companyId, String newName, UUID userId, String username);

    Page<AutomationWorkflowVersionResponse> getWorkflowVersions(UUID id, UUID companyId, Pageable pageable);

    AutomationWorkflowVersionResponse getWorkflowVersion(UUID id, Integer versionNumber, UUID companyId);

    AutomationWorkflowResponse rollbackToVersion(UUID id, Integer versionNumber, UUID companyId, UUID userId, String username);

    List<AutomationExecutionResponse> triggerWorkflowsByEvent(UUID companyId, PublishDomainEventRequest request, UUID userId, String username);
}
