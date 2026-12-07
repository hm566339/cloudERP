-- Add sync failure tracking columns to tenant_integrations
ALTER TABLE tenant_integrations
    ADD COLUMN IF NOT EXISTS last_sync_attempt_at TIMESTAMP,
    ADD COLUMN IF NOT EXISTS last_sync_error TEXT,
    ADD COLUMN IF NOT EXISTS consecutive_failures INTEGER NOT NULL DEFAULT 0;
