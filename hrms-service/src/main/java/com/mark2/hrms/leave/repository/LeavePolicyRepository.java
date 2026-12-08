package com.mark2.hrms.leave.repository;

import com.mark2.hrms.leave.entity.LeavePolicy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface LeavePolicyRepository extends JpaRepository<LeavePolicy, UUID> {
    Page<LeavePolicy> findAllByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);
    Optional<LeavePolicy> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);
}
