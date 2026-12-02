package com.erp.workflow.automation.service;

import com.erp.workflow.automation.dto.request.TriggerAutomationExecutionRequest;
import com.erp.workflow.automation.dto.response.AutomationExecutionResponse;
import com.erp.workflow.automation.dto.response.AutomationStepExecutionResponse;
import com.erp.workflow.automation.enums.AutomationExecutionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface AutomationExecutionHistoryService {

    AutomationExecutionResponse triggerExecution(UUID workflowId, UUID companyId, TriggerAutomationExecutionRequest request, UUID userId, String username);

    default AutomationExecutionResponse triggerInternalEventExecution(UUID workflowId, UUID companyId, TriggerAutomationExecutionRequest request, UUID userId, String username) {
        return triggerExecution(workflowId, companyId, request, userId, username);
    }

    Page<AutomationExecutionResponse> listExecutions(UUID companyId, UUID workflowId, AutomationExecutionStatus status, Pageable pageable);

    AutomationExecutionResponse getExecution(UUID executionId, UUID companyId);

    List<AutomationStepExecutionResponse> getStepExecutions(UUID executionId, UUID companyId);

    AutomationExecutionResponse cancelExecution(UUID executionId, UUID companyId, UUID userId, String username);

    default AutomationExecutionResponse markExecutionFailed(UUID executionId, UUID companyId, String errorMessage) {
        return null;
    }
}
