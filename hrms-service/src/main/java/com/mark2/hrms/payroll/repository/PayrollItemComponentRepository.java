package com.mark2.hrms.payroll.repository;

import com.mark2.hrms.payroll.entity.PayrollItemComponent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PayrollItemComponentRepository extends JpaRepository<PayrollItemComponent, UUID> {
    Page<PayrollItemComponent> findAllByCompanyId(UUID companyId, Pageable pageable);
    List<PayrollItemComponent> findAllByCompanyIdAndPayrollItemId(UUID companyId, UUID payrollItemId);
    void deleteAllByCompanyIdAndPayrollItemId(UUID companyId, UUID payrollItemId);
    Optional<PayrollItemComponent> findByIdAndCompanyId(UUID id, UUID companyId);
}
