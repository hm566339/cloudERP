package com.mark2.hrms.org.repository;

import com.mark2.hrms.org.entity.Designation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface DesignationRepository extends JpaRepository<Designation, UUID> {
    Page<Designation> findAllByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);
    Optional<Designation> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);
    boolean existsByCompanyIdAndCodeAndIsDeletedFalse(UUID companyId, String code);
}
