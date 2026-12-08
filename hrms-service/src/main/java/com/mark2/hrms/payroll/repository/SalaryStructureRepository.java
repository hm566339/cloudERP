package com.mark2.hrms.payroll.repository;

import com.mark2.hrms.payroll.entity.SalaryStructure;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface SalaryStructureRepository extends JpaRepository<SalaryStructure, UUID> {
    Page<SalaryStructure> findAllByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);
    Optional<SalaryStructure> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);
}
