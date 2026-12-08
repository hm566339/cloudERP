# HRMS Outbox & Inbox Event Reliability

- **Transactional Outbox (`hrms_outbox_events`):**
  - Committed atomically in the same PostgreSQL transaction as business changes (`payroll_runs`, `leave_applications`, `payslips`).
  - Worker polls using `WHERE status IN ('PENDING', 'FAILED') AND (next_retry_at IS NULL OR next_retry_at <= CURRENT_TIMESTAMP) ORDER BY created_at FOR UPDATE SKIP LOCKED` backed by `idx_hrms_outbox_poll (status, next_retry_at, created_at)`.
  - Carries `event_version`, `partition_key`, `correlation_id`, `idempotency_key`, `retry_count`, and transitions exhausted failures to `DEAD_LETTER`.
- **Idempotent Inbox (`hrms_inbox_events`):**
  - `UNIQUE (company_id, source_service, idempotency_key)` rejects duplicate incoming callbacks/events (e.g., duplicate `workflow-service` callbacks).
  - `received_at` defaults to `CURRENT_TIMESTAMP`; `processed_at` remains `NULL` until processing succeeds.
- **Notification Dispatch (`notification_dispatch_logs`):**
  - Tracks `communication_request_id` (`communication-service`), `idempotency_key`, `correlation_id`, and retry state without storing sensitive salary/PAN/bank values in payloads.
