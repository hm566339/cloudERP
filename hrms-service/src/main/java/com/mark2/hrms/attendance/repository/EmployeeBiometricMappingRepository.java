package com.mark2.hrms.attendance.repository;

import com.mark2.hrms.attendance.entity.EmployeeBiometricMapping;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface EmployeeBiometricMappingRepository extends JpaRepository<EmployeeBiometricMapping, UUID> {
    Page<EmployeeBiometricMapping> findAllByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);
    Optional<EmployeeBiometricMapping> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);
    Optional<EmployeeBiometricMapping> findByCompanyIdAndDeviceIdAndBiometricUserIdAndIsActiveTrueAndIsDeletedFalse(
            UUID companyId, UUID deviceId, String biometricUserId);
    Optional<EmployeeBiometricMapping> findFirstByCompanyIdAndBiometricUserIdAndIsActiveTrueAndIsDeletedFalse(
            UUID companyId, String biometricUserId);
}
