package com.mark2.hrms.employee.repository;

import com.mark2.hrms.employee.entity.EmployeeProfile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface EmployeeProfileRepository extends JpaRepository<EmployeeProfile, UUID> {
    Page<EmployeeProfile> findAllByCompanyId(UUID companyId, Pageable pageable);
    Optional<EmployeeProfile> findByIdAndCompanyId(UUID id, UUID companyId);
    Optional<EmployeeProfile> findByCompanyIdAndEmployeeId(UUID companyId, UUID employeeId);
}
