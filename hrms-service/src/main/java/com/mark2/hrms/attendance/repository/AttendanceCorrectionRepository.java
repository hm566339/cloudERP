package com.mark2.hrms.attendance.repository;

import com.mark2.hrms.attendance.entity.AttendanceCorrection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AttendanceCorrectionRepository extends JpaRepository<AttendanceCorrection, UUID> {
    Page<AttendanceCorrection> findAllByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);
    Optional<AttendanceCorrection> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);
}
