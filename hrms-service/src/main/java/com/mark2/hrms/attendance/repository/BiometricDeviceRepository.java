package com.mark2.hrms.attendance.repository;

import com.mark2.hrms.attendance.entity.BiometricDevice;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface BiometricDeviceRepository extends JpaRepository<BiometricDevice, UUID> {
    Page<BiometricDevice> findAllByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);
    Optional<BiometricDevice> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);
    Optional<BiometricDevice> findByIdAndIsDeletedFalse(UUID id);
    Optional<BiometricDevice> findByDeviceCodeAndIsDeletedFalse(String deviceCode);
    Optional<BiometricDevice> findByCompanyIdAndDeviceCodeAndIsDeletedFalse(UUID companyId, String deviceCode);
}
