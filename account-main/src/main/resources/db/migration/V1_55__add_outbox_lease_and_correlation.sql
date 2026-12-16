-- V1_55: Add correlation_id, lease_expires_at, and optimistic locking version to einvoice_outbox
-- Supports two-phase RabbitMQ publisher confirmation and stale PUBLISHING lease recovery.

ALTER TABLE einvoice_outbox ADD COLUMN IF NOT EXISTS correlation_id VARCHAR(64);
ALTER TABLE einvoice_outbox ADD COLUMN IF NOT EXISTS lease_expires_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE einvoice_outbox ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

CREATE INDEX IF NOT EXISTS idx_einvoice_outbox_lease
    ON einvoice_outbox(status, lease_expires_at);
