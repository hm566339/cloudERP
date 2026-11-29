package com.erp.workflow.automation.engine.runtime;

import com.erp.workflow.automation.debugger.AutomationExecutionBroadcaster;
import com.erp.workflow.automation.entity.AutomationExecution;
import com.erp.workflow.automation.enums.AutomationExecutionStatus;
import com.erp.workflow.automation.repository.AutomationExecutionRepository;
import com.erp.workflow.exception.ResourceNotFoundException;
import com.erp.workflow.exception.WorkflowValidationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@Slf4j
public class AutomationRecoveryService {

    private final AutomationExecutionRepository executionRepository;
    private final DurableExecutionCoordinator executionCoordinator;
    private final AutomationExecutionBroadcaster broadcaster;

    @Autowired
    public AutomationRecoveryService(
            AutomationExecutionRepository executionRepository,
            DurableExecutionCoordinator executionCoordinator,
            AutomationExecutionBroadcaster broadcaster) {
        this.executionRepository = executionRepository;
        this.executionCoordinator = executionCoordinator;
        this.broadcaster = broadcaster;
    }

    public AutomationRecoveryService(
            AutomationExecutionRepository executionRepository,
            DurableExecutionCoordinator executionCoordinator) {
        this(executionRepository, executionCoordinator, null);
    }

    /**
     * Inspects active executions across tenants that have stalled or exceeded execution thresholds,
     * recovering them or marking them TIMED_OUT.
     *
     * @param timeoutThresholdSeconds Maximum allowed duration for a running execution
     * @return Number of recovered / timed out executions
     */
    @Transactional
    public int recoverStalledExecutions(int timeoutThresholdSeconds) {
        LocalDateTime cutoff = LocalDateTime.now().minusSeconds(timeoutThresholdSeconds);
        Page<AutomationExecution> runningPage = executionRepository.searchExecutions(null, null, AutomationExecutionStatus.RUNNING, PageRequest.of(0, 100));

        int handledCount = 0;
        for (AutomationExecution execution : runningPage.getContent()) {
            if (execution.getStartedAt() != null && execution.getStartedAt().isBefore(cutoff)) {
                log.warn("Execution {} has exceeded timeout threshold (started at {}). Marking TIMED_OUT.",
                        execution.getId(), execution.getStartedAt());
                execution.setStatus(AutomationExecutionStatus.TIMED_OUT);
                execution.setCompletedAt(LocalDateTime.now());
                execution.setDurationMs(Duration.between(execution.getStartedAt(), execution.getCompletedAt()).toMillis());
                execution.setErrorMessage("Execution timed out after exceeding threshold of " + timeoutThresholdSeconds + " seconds.");
                executionRepository.save(execution);
                if (broadcaster != null && execution.getWorkflow() != null) {
                    broadcaster.broadcastExecutionTimedOut(execution.getCompanyId(), execution.getWorkflow().getId(),
                            execution.getId(), execution.getDurationMs(), execution.getErrorMessage());
                }
                handledCount++;
            }
        }

        return handledCount;
    }

    /**
     * Resumes an interrupted or paused execution run.
     */
    @Transactional
    public AutomationExecution resumeExecution(UUID executionId, UUID companyId) {
        AutomationExecution execution = executionRepository.findByIdAndCompanyId(executionId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Execution not found: " + executionId));

        if (execution.getStatus() == AutomationExecutionStatus.COMPLETED ||
            execution.getStatus() == AutomationExecutionStatus.CANCELLED) {
            throw new WorkflowValidationException("Cannot resume execution in terminal status: " + execution.getStatus());
        }

        log.info("Resuming execution {} for company {}", executionId, companyId);
        return executionCoordinator.executeRun(executionId, companyId);
    }
}
