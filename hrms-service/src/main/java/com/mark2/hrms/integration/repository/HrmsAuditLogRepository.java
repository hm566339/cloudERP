package com.mark2.hrms.integration.repository;

import com.mark2.hrms.integration.entity.HrmsAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface HrmsAuditLogRepository extends JpaRepository<HrmsAuditLog, UUID>, JpaSpecificationExecutor<HrmsAuditLog> {
    Optional<HrmsAuditLog> findByIdAndCompanyId(UUID id, UUID companyId);
}
