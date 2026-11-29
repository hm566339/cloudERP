package com.erp.workflow.automation.retention;

import com.erp.workflow.automation.entity.AutomationExecution;
import com.erp.workflow.automation.enums.AutomationExecutionStatus;
import com.erp.workflow.automation.repository.AutomationBranchCoordinationRepository;
import com.erp.workflow.automation.repository.AutomationExecutionRepository;
import com.erp.workflow.automation.repository.AutomationStepExecutionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Enterprise Execution Retention & Pruning Service.
 * Purges historic terminal workflow executions, step traces, and join coordination records
 * past configurable retention periods (default 30 days) to prevent unbounded DB growth.
 * Never deletes active or queued executions.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AutomationRetentionService {

    private final AutomationExecutionRepository executionRepository;
    private final AutomationStepExecutionRepository stepExecutionRepository;
    private final AutomationBranchCoordinationRepository branchCoordinationRepository;

    @Value("${app.automation.retention.days:30}")
    private int defaultRetentionDays;

    private static final Set<AutomationExecutionStatus> TERMINAL_STATUSES = Set.of(
            AutomationExecutionStatus.COMPLETED,
            AutomationExecutionStatus.FAILED,
            AutomationExecutionStatus.CANCELLED,
            AutomationExecutionStatus.TIMED_OUT
    );

    /**
     * Nightly cleanup job scheduled for 02:00 AM server time.
     */
    @Scheduled(cron = "${app.automation.retention.cron:0 0 2 * * ?}")
    public void runNightlyRetentionCleanup() {
        log.info("Starting scheduled automation retention cleanup (retention window: {} days)", defaultRetentionDays);
        AutomationRetentionReport report = cleanupOldExecutions(defaultRetentionDays);
        log.info("Retention cleanup completed: deleted {} executions and associated traces in {}ms",
                report.getDeletedExecutionsCount(), report.getExecutionDurationMs());
    }

    /**
     * Purges terminal executions older than retention threshold across all tenants.
     *
     * @param retentionDays Number of days to retain terminal execution records
     * @return Execution retention summary report
     */
    @Transactional
    public AutomationRetentionReport cleanupOldExecutions(int retentionDays) {
        return cleanupOldExecutionsForTenant(null, retentionDays);
    }

    /**
     * Purges terminal executions older than retention threshold for a specific tenant.
     *
     * @param companyId Tenant company ID (null for all tenants)
     * @param retentionDays Retention threshold in days
     * @return Execution retention summary report
     */
    @Transactional
    public AutomationRetentionReport cleanupOldExecutionsForTenant(UUID companyId, int retentionDays) {
        long startTime = System.currentTimeMillis();
        LocalDateTime cutoff = LocalDateTime.now().minusDays(retentionDays);

        int totalDeletedExecutions = 0;
        int totalDeletedSteps = 0;

        // Process in batches of 200 to avoid long transaction locks
        int batchSize = 200;
        boolean hasMore = true;

        while (hasMore) {
            List<AutomationExecution> batch = executionRepository.findOldTerminalExecutions(
                    companyId,
                    TERMINAL_STATUSES,
                    cutoff,
                    PageRequest.of(0, batchSize)
            );

            if (batch.isEmpty()) {
                hasMore = false;
                break;
            }

            List<UUID> executionIds = batch.stream().map(AutomationExecution::getId).toList();

            // 1. Delete associated branch coordination records
            branchCoordinationRepository.deleteByExecution_IdIn(executionIds);

            // 2. Delete associated step execution trace records
            stepExecutionRepository.deleteByExecution_IdIn(executionIds);
            totalDeletedSteps += executionIds.size(); // estimated base step count

            // 3. Delete parent execution records
            executionRepository.deleteAll(batch);
            totalDeletedExecutions += batch.size();

            if (batch.size() < batchSize) {
                hasMore = false;
            }
        }

        long duration = System.currentTimeMillis() - startTime;
        log.info("Purged {} old executions older than {} (tenant: {}) in {}ms",
                totalDeletedExecutions, cutoff, companyId != null ? companyId : "ALL", duration);

        return AutomationRetentionReport.builder()
                .retentionDays(retentionDays)
                .cutoffDateTime(cutoff)
                .deletedExecutionsCount(totalDeletedExecutions)
                .deletedStepsCount(totalDeletedSteps)
                .executionDurationMs(duration)
                .build();
    }
}
