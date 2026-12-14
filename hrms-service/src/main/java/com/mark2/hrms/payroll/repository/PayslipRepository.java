package com.mark2.hrms.payroll.repository;

import com.mark2.hrms.payroll.entity.Payslip;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PayslipRepository extends JpaRepository<Payslip, UUID> {
    Page<Payslip> findAllByCompanyId(UUID companyId, Pageable pageable);
    Optional<Payslip> findByIdAndCompanyId(UUID id, UUID companyId);
    Optional<Payslip> findByCompanyIdAndPayrollItemId(UUID companyId, UUID payrollItemId);
}
