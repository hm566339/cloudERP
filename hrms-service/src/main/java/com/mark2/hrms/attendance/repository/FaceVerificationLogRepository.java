package com.mark2.hrms.attendance.repository;

import com.mark2.hrms.attendance.entity.FaceVerificationLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface FaceVerificationLogRepository extends JpaRepository<FaceVerificationLog, UUID> {
    Page<FaceVerificationLog> findAllByCompanyId(UUID companyId, Pageable pageable);
    Optional<FaceVerificationLog> findByIdAndCompanyId(UUID id, UUID companyId);
}
