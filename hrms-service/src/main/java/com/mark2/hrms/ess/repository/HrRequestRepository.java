package com.mark2.hrms.ess.repository;

import com.mark2.hrms.ess.entity.HrRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface HrRequestRepository extends JpaRepository<HrRequest, UUID> {
    Page<HrRequest> findAllByCompanyId(UUID companyId, Pageable pageable);
    Optional<HrRequest> findByIdAndCompanyId(UUID id, UUID companyId);
}
