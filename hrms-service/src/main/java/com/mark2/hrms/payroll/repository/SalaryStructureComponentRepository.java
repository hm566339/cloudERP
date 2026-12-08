package com.mark2.hrms.payroll.repository;

import com.mark2.hrms.payroll.entity.SalaryStructureComponent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SalaryStructureComponentRepository extends JpaRepository<SalaryStructureComponent, UUID> {
    Page<SalaryStructureComponent> findAllByCompanyId(UUID companyId, Pageable pageable);
    List<SalaryStructureComponent> findAllByCompanyIdAndSalaryStructureIdOrderBySortOrderAsc(UUID companyId, UUID salaryStructureId);
    Optional<SalaryStructureComponent> findByIdAndCompanyId(UUID id, UUID companyId);
}
