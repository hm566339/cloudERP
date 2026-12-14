-- ==============================================================================
-- V7: Tenant-Scoped Atomic Business Code Sequences & API Idempotency Records
-- ==============================================================================

CREATE TABLE IF NOT EXISTS code_sequences (
    company_id    UUID        NOT NULL,
    entity_type   VARCHAR(40) NOT NULL,
    scope_key     VARCHAR(40) NOT NULL DEFAULT 'DEFAULT',
    current_value BIGINT      NOT NULL DEFAULT 0,
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (company_id, entity_type, scope_key)
);

CREATE INDEX IF NOT EXISTS idx_hrms_code_sequences_company
    ON code_sequences (company_id, entity_type);

CREATE TABLE IF NOT EXISTS hrms_api_idempotency (
    company_id      UUID         NOT NULL,
    idempotency_key VARCHAR(128) NOT NULL,
    endpoint        VARCHAR(120) NOT NULL,
    response_status INT          NOT NULL,
    response_body   JSONB        NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    PRIMARY KEY (company_id, idempotency_key, endpoint)
);
