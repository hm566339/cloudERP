package com.mark2.hrms.ess.repository;

import com.mark2.hrms.ess.entity.HrAnnouncement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface HrAnnouncementRepository extends JpaRepository<HrAnnouncement, UUID> {
    Page<HrAnnouncement> findAllByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);
    Optional<HrAnnouncement> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);
}
