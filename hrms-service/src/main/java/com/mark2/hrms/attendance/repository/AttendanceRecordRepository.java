package com.mark2.hrms.attendance.repository;

import com.mark2.hrms.attendance.entity.AttendanceRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttendanceRecordRepository extends JpaRepository<AttendanceRecord, UUID> {
    Page<AttendanceRecord> findAllByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);
    List<AttendanceRecord> findAllByCompanyIdAndAttendanceDateBetweenAndIsDeletedFalse(UUID companyId, LocalDate startDate, LocalDate endDate);
    Optional<AttendanceRecord> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);
    Optional<AttendanceRecord> findByCompanyIdAndEmployeeIdAndAttendanceDateAndIsDeletedFalse(UUID companyId, UUID employeeId, LocalDate attendanceDate);
}
