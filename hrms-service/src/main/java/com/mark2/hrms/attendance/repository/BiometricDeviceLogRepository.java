package com.mark2.hrms.attendance.repository;

import com.mark2.hrms.attendance.entity.BiometricDeviceLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface BiometricDeviceLogRepository extends JpaRepository<BiometricDeviceLog, UUID> {
    Page<BiometricDeviceLog> findAllByCompanyId(UUID companyId, Pageable pageable);
    Optional<BiometricDeviceLog> findByIdAndCompanyId(UUID id, UUID companyId);
    boolean existsByCompanyIdAndIdempotencyKey(UUID companyId, String idempotencyKey);
}
