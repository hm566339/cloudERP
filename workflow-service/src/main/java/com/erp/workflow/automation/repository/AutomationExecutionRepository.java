package com.erp.workflow.automation.repository;

import com.erp.workflow.automation.entity.AutomationExecution;
import com.erp.workflow.automation.enums.AutomationExecutionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface AutomationExecutionRepository extends JpaRepository<AutomationExecution, UUID> {

    Optional<AutomationExecution> findByIdAndCompanyId(UUID id, UUID companyId);

    Optional<AutomationExecution> findByCompanyIdAndIdempotencyKey(UUID companyId, String idempotencyKey);

    Page<AutomationExecution> findByCompanyIdOrderByStartedAtDesc(UUID companyId, Pageable pageable);

    Page<AutomationExecution> findByWorkflow_IdAndCompanyIdOrderByStartedAtDesc(UUID workflowId, UUID companyId, Pageable pageable);

    @Query("SELECT e FROM AutomationExecution e WHERE (:companyId IS NULL OR e.companyId = :companyId) " +
           "AND (:workflowId IS NULL OR e.workflow.id = :workflowId) " +
           "AND (:status IS NULL OR e.status = :status) " +
           "ORDER BY e.startedAt DESC")
    Page<AutomationExecution> searchExecutions(
            @Param("companyId") UUID companyId,
            @Param("workflowId") UUID workflowId,
            @Param("status") AutomationExecutionStatus status,
            Pageable pageable);

    @Query("SELECT e FROM AutomationExecution e WHERE " +
           "(:companyId IS NULL OR e.companyId = :companyId) AND " +
           "e.status IN (:terminalStatuses) AND " +
           "e.completedAt < :cutoffDate")
    java.util.List<AutomationExecution> findOldTerminalExecutions(
            @Param("companyId") UUID companyId,
            @Param("terminalStatuses") java.util.Collection<AutomationExecutionStatus> terminalStatuses,
            @Param("cutoffDate") java.time.LocalDateTime cutoffDate,
            Pageable pageable);
}
