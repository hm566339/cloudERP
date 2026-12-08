package com.mark2.hrms.payroll.repository;

import com.mark2.hrms.payroll.entity.EmployeeLoan;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EmployeeLoanRepository extends JpaRepository<EmployeeLoan, UUID> {
    Page<EmployeeLoan> findAllByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);
    List<EmployeeLoan> findAllByCompanyIdAndStatusAndIsDeletedFalse(UUID companyId, String status);
    Optional<EmployeeLoan> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);
}
