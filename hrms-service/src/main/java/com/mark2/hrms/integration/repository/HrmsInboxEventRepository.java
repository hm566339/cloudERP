package com.mark2.hrms.integration.repository;

import com.mark2.hrms.integration.entity.HrmsInboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface HrmsInboxEventRepository extends JpaRepository<HrmsInboxEvent, UUID> {
    Optional<HrmsInboxEvent> findByCompanyIdAndSourceServiceAndIdempotencyKey(
            UUID companyId, String sourceService, String idempotencyKey);
}
