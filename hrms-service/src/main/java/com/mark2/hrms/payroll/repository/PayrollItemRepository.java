package com.mark2.hrms.payroll.repository;

import com.mark2.hrms.payroll.entity.PayrollItem;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PayrollItemRepository extends JpaRepository<PayrollItem, UUID> {
    Page<PayrollItem> findAllByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);
    List<PayrollItem> findAllByCompanyIdAndPayrollRunIdAndIsDeletedFalse(UUID companyId, UUID payrollRunId);
    Optional<PayrollItem> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);
    Optional<PayrollItem> findByCompanyIdAndPayrollRunIdAndEmployeeIdAndIsDeletedFalse(UUID companyId, UUID payrollRunId, UUID employeeId);
}
