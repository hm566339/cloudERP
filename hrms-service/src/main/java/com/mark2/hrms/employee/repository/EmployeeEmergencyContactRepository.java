package com.mark2.hrms.employee.repository;

import com.mark2.hrms.employee.entity.EmployeeEmergencyContact;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface EmployeeEmergencyContactRepository extends JpaRepository<EmployeeEmergencyContact, UUID> {
    Page<EmployeeEmergencyContact> findAllByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);
    Optional<EmployeeEmergencyContact> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);
}
