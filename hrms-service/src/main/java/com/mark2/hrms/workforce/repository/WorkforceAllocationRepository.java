package com.mark2.hrms.workforce.repository;

import com.mark2.hrms.workforce.entity.WorkforceAllocation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface WorkforceAllocationRepository extends JpaRepository<WorkforceAllocation, UUID> {
    Page<WorkforceAllocation> findAllByCompanyId(UUID companyId, Pageable pageable);
    Optional<WorkforceAllocation> findByIdAndCompanyId(UUID id, UUID companyId);
}
