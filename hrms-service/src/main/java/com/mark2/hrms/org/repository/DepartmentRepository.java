package com.mark2.hrms.org.repository;

import com.mark2.hrms.org.entity.Department;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface DepartmentRepository extends JpaRepository<Department, UUID> {
    Page<Department> findAllByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);
    Optional<Department> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);
    boolean existsByCompanyIdAndCodeAndIsDeletedFalse(UUID companyId, String code);
}
