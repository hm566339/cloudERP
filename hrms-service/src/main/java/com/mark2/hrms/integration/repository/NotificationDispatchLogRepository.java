package com.mark2.hrms.integration.repository;

import com.mark2.hrms.integration.entity.NotificationDispatchLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface NotificationDispatchLogRepository extends JpaRepository<NotificationDispatchLog, UUID> {
    Optional<NotificationDispatchLog> findByCompanyIdAndIdempotencyKey(UUID companyId, String idempotencyKey);
    boolean existsByCompanyIdAndIdempotencyKey(UUID companyId, String idempotencyKey);
}
