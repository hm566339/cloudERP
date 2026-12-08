package com.mark2.hrms.payroll.repository;

import com.mark2.hrms.payroll.entity.PayrollRun;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PayrollRunRepository extends JpaRepository<PayrollRun, UUID> {
    Page<PayrollRun> findAllByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);
    List<PayrollRun> findAllByCompanyIdAndIsDeletedFalse(UUID companyId);
    Optional<PayrollRun> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);
}
