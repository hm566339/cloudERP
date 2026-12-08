package com.mark2.hrms.payroll.repository;

import com.mark2.hrms.common.enums.PostingType;
import com.mark2.hrms.payroll.entity.PayrollAccountingPosting;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PayrollAccountingPostingRepository extends JpaRepository<PayrollAccountingPosting, UUID> {
    Page<PayrollAccountingPosting> findAllByCompanyId(UUID companyId, Pageable pageable);
    Optional<PayrollAccountingPosting> findByIdAndCompanyId(UUID id, UUID companyId);
    boolean existsByCompanyIdAndIdempotencyKey(UUID companyId, String idempotencyKey);
    boolean existsByCompanyIdAndReversalOfPostingIdAndPostingType(UUID companyId, UUID reversalOfPostingId, PostingType postingType);
}
