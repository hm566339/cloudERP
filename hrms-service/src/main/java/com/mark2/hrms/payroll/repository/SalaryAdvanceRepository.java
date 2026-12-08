package com.mark2.hrms.payroll.repository;

import com.mark2.hrms.common.enums.ApprovalStatus;
import com.mark2.hrms.payroll.entity.SalaryAdvance;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SalaryAdvanceRepository extends JpaRepository<SalaryAdvance, UUID> {
    Page<SalaryAdvance> findAllByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);
    List<SalaryAdvance> findAllByCompanyIdAndStatusAndIsDeletedFalse(UUID companyId, ApprovalStatus status);
    Optional<SalaryAdvance> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);
}
