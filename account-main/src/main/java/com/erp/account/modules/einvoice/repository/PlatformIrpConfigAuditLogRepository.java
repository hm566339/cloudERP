package com.erp.account.modules.einvoice.repository;

import com.erp.account.modules.einvoice.entity.PlatformIrpConfigAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface PlatformIrpConfigAuditLogRepository extends JpaRepository<PlatformIrpConfigAuditLog, UUID> {
    List<PlatformIrpConfigAuditLog> findByEnvironmentOrderByCreatedAtDesc(String environment);
}
