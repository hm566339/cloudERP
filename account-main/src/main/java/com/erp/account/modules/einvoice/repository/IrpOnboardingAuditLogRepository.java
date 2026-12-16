package com.erp.account.modules.einvoice.repository;

import com.erp.account.modules.einvoice.entity.IrpOnboardingAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface IrpOnboardingAuditLogRepository extends JpaRepository<IrpOnboardingAuditLog, UUID> {
    List<IrpOnboardingAuditLog> findByCompanyIdAndGstRegistrationIdOrderByCreatedAtDesc(UUID companyId, UUID gstRegistrationId);
}
