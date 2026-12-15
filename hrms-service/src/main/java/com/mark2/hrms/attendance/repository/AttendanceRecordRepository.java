package com.mark2.hrms.attendance.repository;

import com.mark2.hrms.attendance.entity.AttendanceRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttendanceRecordRepository extends JpaRepository<AttendanceRecord, UUID> {
    Page<AttendanceRecord> findAllByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);

    @Query("""
            SELECT ar FROM AttendanceRecord ar
            LEFT JOIN com.mark2.hrms.employee.entity.Employee e
              ON e.id = ar.employeeId AND e.companyId = ar.companyId AND e.isDeletedFalse = true
            WHERE ar.companyId = :companyId
              AND ar.isDeleted = false
              AND (
                LOWER(COALESCE(e.employeeCode, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(COALESCE(e.firstName, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(COALESCE(e.lastName, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(CAST(ar.status AS string)) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(COALESCE(ar.remarks, '')) LIKE LOWER(CONCAT('%', :search, '%'))
              )
            """)
    Page<AttendanceRecord> searchByCompanyId(@Param("companyId") UUID companyId,
                                             @Param("search") String search,
                                             Pageable pageable);
    List<AttendanceRecord> findAllByCompanyIdAndAttendanceDateBetweenAndIsDeletedFalse(UUID companyId, LocalDate startDate, LocalDate endDate);
    Optional<AttendanceRecord> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);
    Optional<AttendanceRecord> findByCompanyIdAndEmployeeIdAndAttendanceDateAndIsDeletedFalse(UUID companyId, UUID employeeId, LocalDate attendanceDate);
}
