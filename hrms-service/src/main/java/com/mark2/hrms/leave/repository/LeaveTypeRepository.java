package com.mark2.hrms.leave.repository;

import com.mark2.hrms.leave.entity.LeaveType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface LeaveTypeRepository extends JpaRepository<LeaveType, UUID> {
    Page<LeaveType> findAllByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);
    Optional<LeaveType> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);
}
