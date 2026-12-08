package com.mark2.hrms.attendance.repository;

import com.mark2.hrms.attendance.entity.AttendancePunch;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttendancePunchRepository extends JpaRepository<AttendancePunch, UUID> {
    Page<AttendancePunch> findAllByCompanyId(UUID companyId, Pageable pageable);
    List<AttendancePunch> findAllByCompanyIdAndEmployeeIdAndPunchTimeBetweenOrderByPunchTimeAsc(
            UUID companyId, UUID employeeId, OffsetDateTime start, OffsetDateTime end);
    Optional<AttendancePunch> findByIdAndCompanyId(UUID id, UUID companyId);
    Optional<AttendancePunch> findByCompanyIdAndIdempotencyKey(UUID companyId, String idempotencyKey);
}
