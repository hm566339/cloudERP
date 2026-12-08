package com.mark2.hrms.payroll.repository;

import com.mark2.hrms.payroll.entity.EmployeeSalary;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EmployeeSalaryRepository extends JpaRepository<EmployeeSalary, UUID> {
    Page<EmployeeSalary> findAllByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);
    List<EmployeeSalary> findAllByCompanyIdAndIsDeletedFalse(UUID companyId);
    Optional<EmployeeSalary> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);
}
