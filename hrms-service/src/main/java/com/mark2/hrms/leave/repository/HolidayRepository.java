package com.mark2.hrms.leave.repository;

import com.mark2.hrms.leave.entity.Holiday;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface HolidayRepository extends JpaRepository<Holiday, UUID> {
    Page<Holiday> findAllByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);
    Optional<Holiday> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);
}
