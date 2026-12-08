package com.mark2.hrms.leave.repository;

import com.mark2.hrms.leave.entity.LeaveLedgerEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface LeaveLedgerEntryRepository extends JpaRepository<LeaveLedgerEntry, UUID> {
    Page<LeaveLedgerEntry> findAllByCompanyId(UUID companyId, Pageable pageable);
    Optional<LeaveLedgerEntry> findByIdAndCompanyId(UUID id, UUID companyId);
    boolean existsByCompanyIdAndIdempotencyKey(UUID companyId, String idempotencyKey);
}
