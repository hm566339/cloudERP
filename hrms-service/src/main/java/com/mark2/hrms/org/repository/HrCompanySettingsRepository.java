package com.mark2.hrms.org.repository;

import com.mark2.hrms.org.entity.HrCompanySettings;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface HrCompanySettingsRepository extends JpaRepository<HrCompanySettings, UUID> {
    Page<HrCompanySettings> findAllByCompanyId(UUID companyId, Pageable pageable);
    Optional<HrCompanySettings> findByCompanyId(UUID companyId);
    Optional<HrCompanySettings> findByIdAndCompanyId(UUID id, UUID companyId);
}
