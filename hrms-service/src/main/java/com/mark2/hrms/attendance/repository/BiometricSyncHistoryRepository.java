package com.mark2.hrms.attendance.repository;

import com.mark2.hrms.attendance.entity.BiometricSyncHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface BiometricSyncHistoryRepository extends JpaRepository<BiometricSyncHistory, UUID> {
    Page<BiometricSyncHistory> findAllByCompanyId(UUID companyId, Pageable pageable);
    Optional<BiometricSyncHistory> findByIdAndCompanyId(UUID id, UUID companyId);
}
