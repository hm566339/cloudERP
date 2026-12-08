package com.mark2.hrms.attendance.repository;

import com.mark2.hrms.attendance.entity.EmployeeFaceProfile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface EmployeeFaceProfileRepository extends JpaRepository<EmployeeFaceProfile, UUID> {
    Page<EmployeeFaceProfile> findAllByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);
    Optional<EmployeeFaceProfile> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);
}
