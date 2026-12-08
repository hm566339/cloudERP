package com.mark2.hrms.leave.repository;

import com.mark2.hrms.common.enums.ApprovalStatus;
import com.mark2.hrms.leave.entity.LeaveApplication;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LeaveApplicationRepository extends JpaRepository<LeaveApplication, UUID> {
    Page<LeaveApplication> findAllByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);
    List<LeaveApplication> findAllByCompanyIdAndIsDeletedFalse(UUID companyId);
    List<LeaveApplication> findAllByCompanyIdAndStatusAndFromDateLessThanEqualAndToDateGreaterThanEqualAndIsDeletedFalse(
            UUID companyId, ApprovalStatus status, LocalDate periodEnd, LocalDate periodStart);
    Optional<LeaveApplication> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);
}
