package com.mark2.hrms.attendance.repository;

import com.mark2.hrms.attendance.entity.FaceRecognitionCamera;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface FaceRecognitionCameraRepository extends JpaRepository<FaceRecognitionCamera, UUID> {
    Page<FaceRecognitionCamera> findAllByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);
    Optional<FaceRecognitionCamera> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);
}
