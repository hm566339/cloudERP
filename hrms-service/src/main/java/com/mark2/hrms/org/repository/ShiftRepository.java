package com.mark2.hrms.org.repository;

import com.mark2.hrms.org.entity.Shift;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ShiftRepository extends JpaRepository<Shift, UUID> {
    Page<Shift> findAllByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);
    Optional<Shift> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);
    boolean existsByCompanyIdAndCodeAndIsDeletedFalse(UUID companyId, String code);
}
