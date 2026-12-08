package com.mark2.hrms.integration.repository;

import com.mark2.hrms.integration.entity.HrmsOutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HrmsOutboxEventRepository extends JpaRepository<HrmsOutboxEvent, UUID> {

    boolean existsByCompanyIdAndIdempotencyKey(UUID companyId, String idempotencyKey);

    Optional<HrmsOutboxEvent> findByCompanyIdAndIdempotencyKey(UUID companyId, String idempotencyKey);

    @Query(value = """
            SELECT * FROM hrms_outbox_events
            WHERE status IN ('PENDING', 'FAILED')
              AND (next_retry_at IS NULL OR next_retry_at <= NOW())
            ORDER BY status, next_retry_at NULLS FIRST, created_at
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<HrmsOutboxEvent> claimPendingEvents(@Param("batchSize") int batchSize);
}
