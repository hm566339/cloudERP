package com.erp.workflow.automation.repository;

import com.erp.workflow.automation.entity.AutomationWorkflowVersion;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface AutomationWorkflowVersionRepository extends JpaRepository<AutomationWorkflowVersion, UUID> {

    Optional<AutomationWorkflowVersion> findByWorkflow_IdAndVersionNumberAndCompanyId(UUID workflowId, Integer versionNumber, UUID companyId);

    Optional<AutomationWorkflowVersion> findTopByWorkflow_IdAndCompanyIdOrderByVersionNumberDesc(UUID workflowId, UUID companyId);

    Page<AutomationWorkflowVersion> findByWorkflow_IdAndCompanyIdOrderByVersionNumberDesc(UUID workflowId, UUID companyId, Pageable pageable);
}
