package com.erp.workflow.automation.repository;

import com.erp.workflow.automation.entity.AutomationStepExecution;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AutomationStepExecutionRepository extends JpaRepository<AutomationStepExecution, UUID> {

    List<AutomationStepExecution> findByExecution_IdAndCompanyIdOrderByStartedAtAsc(UUID executionId, UUID companyId);

    Optional<AutomationStepExecution> findByExecution_IdAndNodeIdAndCompanyId(UUID executionId, String nodeId, UUID companyId);

    void deleteByExecution_IdIn(Collection<UUID> executionIds);
}
