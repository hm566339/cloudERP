package com.erp.workflow.automation.repository;

import com.erp.workflow.automation.entity.AutomationBranchCoordination;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AutomationBranchCoordinationRepository extends JpaRepository<AutomationBranchCoordination, UUID> {

    Optional<AutomationBranchCoordination> findByExecution_IdAndJoinNodeIdAndCompanyId(UUID executionId, String joinNodeId, UUID companyId);

    void deleteByExecution_IdIn(Collection<UUID> executionIds);
}
