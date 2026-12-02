package com.erp.workflow.automation.service.impl;

import com.erp.workflow.automation.dto.request.TriggerAutomationExecutionRequest;
import com.erp.workflow.automation.dto.response.AutomationExecutionResponse;
import com.erp.workflow.automation.dto.response.AutomationStepExecutionResponse;
import com.erp.workflow.automation.entity.AutomationExecution;
import com.erp.workflow.automation.entity.AutomationStepExecution;
import com.erp.workflow.automation.entity.AutomationWorkflow;
import com.erp.workflow.automation.entity.AutomationWorkflowVersion;
import com.erp.workflow.automation.enums.AutomationAuditEventType;
import com.erp.workflow.automation.enums.AutomationExecutionStatus;
import com.erp.workflow.automation.enums.AutomationTriggerSource;
import com.erp.workflow.automation.repository.AutomationExecutionRepository;
import com.erp.workflow.automation.repository.AutomationStepExecutionRepository;
import com.erp.workflow.automation.repository.AutomationWorkflowRepository;
import com.erp.workflow.automation.repository.AutomationWorkflowVersionRepository;
import com.erp.workflow.automation.security.AutomationSecurityService;
import com.erp.workflow.automation.security.SensitiveDataMasker;
import com.erp.workflow.automation.service.AutomationAuditService;
import com.erp.workflow.automation.service.AutomationExecutionHistoryService;
import com.erp.workflow.exception.ResourceNotFoundException;
import com.erp.workflow.exception.WorkflowValidationException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AutomationExecutionHistoryServiceImpl implements AutomationExecutionHistoryService {

    private final AutomationExecutionRepository executionRepository;
    private final AutomationStepExecutionRepository stepExecutionRepository;
    private final AutomationWorkflowRepository workflowRepository;
    private final AutomationWorkflowVersionRepository versionRepository;
    private final AutomationAuditService auditService;

    @Autowired(required = false)
    private SensitiveDataMasker sensitiveDataMasker;

    private final SensitiveDataMasker defaultMasker = new SensitiveDataMasker();

    @Autowired(required = false)
    private AutomationSecurityService securityService;

    public void setSecurityService(AutomationSecurityService securityService) {
        this.securityService = securityService;
    }

    @Override
    @Transactional
    public AutomationExecutionResponse triggerExecution(UUID workflowId, UUID companyId, TriggerAutomationExecutionRequest request, UUID userId, String username) {
        return doTriggerExecution(workflowId, companyId, request, userId, username, true);
    }

    @Override
    @Transactional
    public AutomationExecutionResponse triggerInternalEventExecution(UUID workflowId, UUID companyId, TriggerAutomationExecutionRequest request, UUID userId, String username) {
        return doTriggerExecution(workflowId, companyId, request, userId, username, false);
    }

    private AutomationExecutionResponse doTriggerExecution(UUID workflowId, UUID companyId, TriggerAutomationExecutionRequest request, UUID userId, String username, boolean enforceUserRbac) {
        if (securityService != null) {
            if (enforceUserRbac) {
                securityService.checkCanExecute(companyId);
            }
            securityService.validateExecutionConcurrency(companyId);
            if (request != null && request.getTriggerPayload() != null) {
                securityService.validatePayloadQuota(request.getTriggerPayload());
            }
        }

        AutomationWorkflow workflow = workflowRepository.findByIdAndCompanyIdAndIsDeletedFalse(workflowId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("AutomationWorkflow not found with ID: " + workflowId));

        AutomationWorkflowVersion version = null;
        int versionNumber;

        if (request != null && request.getWorkflowVersionId() != null) {
            version = versionRepository.findById(request.getWorkflowVersionId())
                    .filter(v -> v.getCompanyId().equals(companyId))
                    .orElseThrow(() -> new ResourceNotFoundException("WorkflowVersion not found with ID: " + request.getWorkflowVersionId()));
            versionNumber = version.getVersionNumber();
        } else if (workflow.getPublishedVersion() != null) {
            version = versionRepository.findByWorkflow_IdAndVersionNumberAndCompanyId(workflowId, workflow.getPublishedVersion(), companyId)
                    .orElse(null);
            versionNumber = workflow.getPublishedVersion();
        } else {
            // Running manual test of draft graph
            versionNumber = 0;
        }

        String idempotencyKey = (request != null && StringUtils.hasText(request.getIdempotencyKey()))
                ? request.getIdempotencyKey().trim()
                : UUID.randomUUID().toString();

        // Check for existing execution under this idempotency key
        var existingOpt = executionRepository.findByCompanyIdAndIdempotencyKey(companyId, idempotencyKey);
        if (existingOpt.isPresent()) {
            return toExecutionResponse(existingOpt.get());
        }

        AutomationTriggerSource triggerSource = (request != null && request.getTriggerSource() != null)
                ? request.getTriggerSource()
                : AutomationTriggerSource.MANUAL_TEST;

        String payload = (request != null && request.getTriggerPayload() != null)
                ? request.getTriggerPayload()
                : "{}";

        AutomationExecution execution = AutomationExecution.builder()
                .companyId(companyId)
                .workflow(workflow)
                .workflowVersion(version)
                .versionNumber(versionNumber)
                .triggerSource(triggerSource)
                .idempotencyKey(idempotencyKey)
                .status(AutomationExecutionStatus.QUEUED)
                .triggerPayload(payload)
                .contextData("{}")
                .startedAt(LocalDateTime.now())
                .version(0L)
                .build();

        AutomationExecution saved = executionRepository.save(execution);

        auditService.recordEvent(
                companyId,
                workflowId,
                saved.getId(),
                AutomationAuditEventType.EXECUTION_TRIGGERED,
                userId,
                username,
                "Triggered execution for workflow: " + workflow.getName() + " (Source: " + triggerSource + ")",
                payload,
                null
        );

        return toExecutionResponse(saved);
    }

    @Override
    @Transactional
    public AutomationExecutionResponse markExecutionFailed(UUID executionId, UUID companyId, String errorMessage) {
        if (executionId == null || companyId == null) {
            return null;
        }
        return executionRepository.findByIdAndCompanyId(executionId, companyId)
                .map(execution -> {
                    if (execution.getStatus() == AutomationExecutionStatus.QUEUED
                            || execution.getStatus() == AutomationExecutionStatus.RUNNING) {
                        execution.setStatus(AutomationExecutionStatus.FAILED);
                        execution.setCompletedAt(LocalDateTime.now());
                        if (execution.getStartedAt() != null) {
                            execution.setDurationMs(java.time.Duration.between(execution.getStartedAt(), execution.getCompletedAt()).toMillis());
                        }
                        execution.setErrorMessage(StringUtils.hasText(errorMessage) ? errorMessage : "Execution failed");
                        return toExecutionResponse(executionRepository.save(execution));
                    }
                    return toExecutionResponse(execution);
                })
                .orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AutomationExecutionResponse> listExecutions(UUID companyId, UUID workflowId, AutomationExecutionStatus status, Pageable pageable) {
        if (securityService != null) {
            securityService.checkCanRead(companyId);
        }
        return executionRepository.searchExecutions(companyId, workflowId, status, pageable)
                .map(this::toExecutionResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public AutomationExecutionResponse getExecution(UUID executionId, UUID companyId) {
        if (securityService != null) {
            securityService.checkCanRead(companyId);
        }
        AutomationExecution execution = executionRepository.findByIdAndCompanyId(executionId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Execution not found with ID: " + executionId));
        return toExecutionResponse(execution);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AutomationStepExecutionResponse> getStepExecutions(UUID executionId, UUID companyId) {
        if (securityService != null) {
            securityService.checkCanRead(companyId);
        }
        // Enforce company isolation
        executionRepository.findByIdAndCompanyId(executionId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Execution not found with ID: " + executionId));

        return stepExecutionRepository.findByExecution_IdAndCompanyIdOrderByStartedAtAsc(executionId, companyId)
                .stream()
                .map(this::toStepResponse)
                .toList();
    }

    @Override
    @Transactional
    public AutomationExecutionResponse cancelExecution(UUID executionId, UUID companyId, UUID userId, String username) {
        if (securityService != null) {
            securityService.checkCanExecute(companyId);
        }
        AutomationExecution execution = executionRepository.findByIdAndCompanyId(executionId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Execution not found with ID: " + executionId));

        if (execution.getStatus() == AutomationExecutionStatus.COMPLETED ||
            execution.getStatus() == AutomationExecutionStatus.FAILED ||
            execution.getStatus() == AutomationExecutionStatus.CANCELLED) {
            throw new WorkflowValidationException("Cannot cancel execution in final status: " + execution.getStatus());
        }

        execution.setStatus(AutomationExecutionStatus.CANCELLED);
        execution.setCompletedAt(LocalDateTime.now());
        if (execution.getStartedAt() != null) {
            execution.setDurationMs(java.time.Duration.between(execution.getStartedAt(), execution.getCompletedAt()).toMillis());
        }
        execution.setErrorMessage("Execution cancelled by user: " + username);

        AutomationExecution saved = executionRepository.save(execution);

        auditService.recordEvent(
                companyId,
                execution.getWorkflow().getId(),
                execution.getId(),
                AutomationAuditEventType.EXECUTION_CANCELLED,
                userId,
                username,
                "Cancelled execution ID: " + executionId,
                null,
                null
        );

        return toExecutionResponse(saved);
    }

    @Override
    @Transactional
    public AutomationExecutionResponse markExecutionFailed(UUID executionId, UUID companyId, String errorMessage) {
        if (executionId == null || companyId == null) {
            return null;
        }
        return executionRepository.findByIdAndCompanyId(executionId, companyId)
                .map(execution -> {
                    if (execution.getStatus() == AutomationExecutionStatus.QUEUED
                            || execution.getStatus() == AutomationExecutionStatus.RUNNING) {
                        execution.setStatus(AutomationExecutionStatus.FAILED);
                        execution.setCompletedAt(LocalDateTime.now());
                        if (execution.getStartedAt() != null) {
                            execution.setDurationMs(java.time.Duration.between(execution.getStartedAt(), execution.getCompletedAt()).toMillis());
                        }
                        execution.setErrorMessage(StringUtils.hasText(errorMessage) ? errorMessage : "Execution failed");
                        return toExecutionResponse(executionRepository.save(execution));
                    }
                    return toExecutionResponse(execution);
                })
                .orElse(null);
    }

    private AutomationExecutionResponse toExecutionResponse(AutomationExecution e) {
        SensitiveDataMasker masker = sensitiveDataMasker != null ? sensitiveDataMasker : defaultMasker;
        return AutomationExecutionResponse.builder()
                .id(e.getId())
                .companyId(e.getCompanyId())
                .workflowId(e.getWorkflow().getId())
                .workflowName(e.getWorkflow().getName())
                .workflowVersionId(e.getWorkflowVersion() != null ? e.getWorkflowVersion().getId() : null)
                .versionNumber(e.getVersionNumber())
                .triggerSource(e.getTriggerSource())
                .idempotencyKey(e.getIdempotencyKey())
                .status(e.getStatus())
                .triggerPayload(masker.maskStringValue(e.getTriggerPayload()))
                .contextData(masker.maskStringValue(e.getContextData()))
                .errorMessage(masker.maskStringValue(e.getErrorMessage()))
                .startedAt(e.getStartedAt())
                .completedAt(e.getCompletedAt())
                .durationMs(e.getDurationMs())
                .build();
    }

    private AutomationStepExecutionResponse toStepResponse(AutomationStepExecution s) {
        SensitiveDataMasker masker = sensitiveDataMasker != null ? sensitiveDataMasker : defaultMasker;
        return AutomationStepExecutionResponse.builder()
                .id(s.getId())
                .executionId(s.getExecution().getId())
                .companyId(s.getCompanyId())
                .nodeId(s.getNodeId())
                .nodeType(s.getNodeType())
                .nodeName(s.getNodeName())
                .status(s.getStatus())
                .inputPayload(masker.maskStringValue(s.getInputPayload()))
                .outputPayload(masker.maskStringValue(s.getOutputPayload()))
                .errorDetails(masker.maskStringValue(s.getErrorDetails()))
                .retryCount(s.getRetryCount())
                .startedAt(s.getStartedAt())
                .completedAt(s.getCompletedAt())
                .durationMs(s.getDurationMs())
                .build();
    }
}
