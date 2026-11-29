package com.erp.workflow.automation.repository;

import com.erp.workflow.automation.entity.AutomationCredentialRef;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface AutomationCredentialRefRepository extends JpaRepository<AutomationCredentialRef, UUID> {

    Optional<AutomationCredentialRef> findByIdAndCompanyId(UUID id, UUID companyId);

    Optional<AutomationCredentialRef> findByCompanyIdAndCredentialName(UUID companyId, String credentialName);

    boolean existsByCompanyIdAndCredentialName(UUID companyId, String credentialName);

    Page<AutomationCredentialRef> findByCompanyIdOrderByCredentialNameAsc(UUID companyId, Pageable pageable);
}
