package com.erp.workflow.automation.repository;

import com.erp.workflow.automation.entity.AutomationWebhookEndpoint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface AutomationWebhookEndpointRepository extends JpaRepository<AutomationWebhookEndpoint, UUID> {

    Optional<AutomationWebhookEndpoint> findByIdAndCompanyId(UUID id, UUID companyId);

    Optional<AutomationWebhookEndpoint> findByEndpointPathAndIsActiveTrue(String endpointPath);

    Optional<AutomationWebhookEndpoint> findByWorkflow_IdAndCompanyId(UUID workflowId, UUID companyId);
}
