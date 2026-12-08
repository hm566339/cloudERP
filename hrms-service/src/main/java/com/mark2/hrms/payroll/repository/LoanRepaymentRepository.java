package com.mark2.hrms.payroll.repository;

import com.mark2.hrms.payroll.entity.LoanRepayment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface LoanRepaymentRepository extends JpaRepository<LoanRepayment, UUID> {
    Page<LoanRepayment> findAllByCompanyId(UUID companyId, Pageable pageable);
    Optional<LoanRepayment> findByIdAndCompanyId(UUID id, UUID companyId);
}
