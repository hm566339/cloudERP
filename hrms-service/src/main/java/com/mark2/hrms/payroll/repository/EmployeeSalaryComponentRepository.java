package com.mark2.hrms.payroll.repository;

import com.mark2.hrms.payroll.entity.EmployeeSalaryComponent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface EmployeeSalaryComponentRepository extends JpaRepository<EmployeeSalaryComponent, UUID> {
    Page<EmployeeSalaryComponent> findAllByCompanyId(UUID companyId, Pageable pageable);
    Optional<EmployeeSalaryComponent> findByIdAndCompanyId(UUID id, UUID companyId);
}
