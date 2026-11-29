package com.erp.workflow.automation.repository;

import com.erp.workflow.automation.entity.AutomationAuditEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface AutomationAuditEventRepository extends JpaRepository<AutomationAuditEvent, UUID> {

    Page<AutomationAuditEvent> findByCompanyIdOrderByCreatedAtDesc(UUID companyId, Pageable pageable);

    Page<AutomationAuditEvent> findByWorkflowIdAndCompanyIdOrderByCreatedAtDesc(UUID workflowId, UUID companyId, Pageable pageable);

    Page<AutomationAuditEvent> findByExecutionIdAndCompanyIdOrderByCreatedAtDesc(UUID executionId, UUID companyId, Pageable pageable);
}
