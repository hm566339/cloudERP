package com.mark2.hrms.employee.repository;

import com.mark2.hrms.employee.entity.EmployeeEmploymentHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface EmployeeEmploymentHistoryRepository extends JpaRepository<EmployeeEmploymentHistory, UUID> {
    Page<EmployeeEmploymentHistory> findAllByCompanyId(UUID companyId, Pageable pageable);
    Optional<EmployeeEmploymentHistory> findByIdAndCompanyId(UUID id, UUID companyId);
}
