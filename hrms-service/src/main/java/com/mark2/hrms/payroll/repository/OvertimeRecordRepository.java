package com.mark2.hrms.payroll.repository;

import com.mark2.hrms.common.enums.ApprovalStatus;
import com.mark2.hrms.payroll.entity.OvertimeRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OvertimeRecordRepository extends JpaRepository<OvertimeRecord, UUID> {
    Page<OvertimeRecord> findAllByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);
    List<OvertimeRecord> findAllByCompanyIdAndStatusAndOvertimeDateBetweenAndIsDeletedFalse(
            UUID companyId, ApprovalStatus status, LocalDate startDate, LocalDate endDate);
    Optional<OvertimeRecord> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);
}
