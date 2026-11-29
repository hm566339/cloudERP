package com.erp.workflow.automation.repository;

import com.erp.workflow.automation.entity.AutomationSchedule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AutomationScheduleRepository extends JpaRepository<AutomationSchedule, UUID> {

    Optional<AutomationSchedule> findByWorkflow_IdAndCompanyId(UUID workflowId, UUID companyId);

    List<AutomationSchedule> findByIsActiveTrue();
}
