package com.erp.account.modules.einvoice.repository;

import com.erp.account.modules.einvoice.entity.EInvoiceOutbox;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EInvoiceOutboxRepository extends JpaRepository<EInvoiceOutbox, UUID> {
    List<EInvoiceOutbox> findByStatusOrderByCreatedAtAsc(String status, Pageable pageable);

    @Query("SELECT o.id FROM EInvoiceOutbox o WHERE o.status = 'PENDING' OR (o.status = 'PUBLISHING' AND o.leaseExpiresAt < :now) ORDER BY o.createdAt ASC")
    List<UUID> findClaimableOutboxIds(@Param("now") LocalDateTime now, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM EInvoiceOutbox o WHERE o.id = :id")
    Optional<EInvoiceOutbox> findWithLockById(@Param("id") UUID id);

    Optional<EInvoiceOutbox> findFirstByJobIdOrderByCreatedAtDesc(UUID jobId);
    Optional<EInvoiceOutbox> findFirstByInvoiceIdAndCompanyIdOrderByCreatedAtDesc(UUID invoiceId, UUID companyId);
}
