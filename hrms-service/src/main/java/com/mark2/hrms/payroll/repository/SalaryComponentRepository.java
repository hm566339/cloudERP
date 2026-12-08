package com.mark2.hrms.payroll.repository;

import com.mark2.hrms.payroll.entity.SalaryComponent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface SalaryComponentRepository extends JpaRepository<SalaryComponent, UUID> {
    Page<SalaryComponent> findAllByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);
    Optional<SalaryComponent> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);
}
