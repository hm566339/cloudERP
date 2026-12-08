package com.mark2.hrms.payroll.repository;

import com.mark2.hrms.payroll.entity.PayrollArrear;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PayrollArrearRepository extends JpaRepository<PayrollArrear, UUID> {
    Page<PayrollArrear> findAllByCompanyId(UUID companyId, Pageable pageable);
    List<PayrollArrear> findAllByCompanyIdAndArrearMonthAndArrearYear(UUID companyId, Integer arrearMonth, Integer arrearYear);
    Optional<PayrollArrear> findByIdAndCompanyId(UUID id, UUID companyId);
}
