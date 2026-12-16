-- V1_53: System Admin-managed Platform IRIS IRP Provider Configuration (DB-only, encrypted at rest)
-- Encryption master keys are NEVER stored in the database.

CREATE TABLE IF NOT EXISTS platform_irp_provider_config (
    id UUID PRIMARY KEY,
    provider VARCHAR(50) NOT NULL DEFAULT 'IRIS_IRP',
    environment VARCHAR(20) NOT NULL,
    portal_base_url VARCHAR(500) NOT NULL,
    core_base_url VARCHAR(500) NOT NULL,
    encrypted_portal_id TEXT,
    encrypted_portal_username TEXT,
    encrypted_portal_password TEXT,
    encrypted_core_client_id TEXT,
    encrypted_core_client_secret TEXT,
    approval_status VARCHAR(30) NOT NULL DEFAULT 'NOT_CONFIGURED',
    approval_reference VARCHAR(255),
    approved_by UUID,
    approved_by_name VARCHAR(255),
    approved_at TIMESTAMP,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    updated_by UUID,
    CONSTRAINT uq_platform_irp_provider_env UNIQUE (provider, environment)
);

CREATE INDEX IF NOT EXISTS idx_platform_irp_provider_env
    ON platform_irp_provider_config (provider, environment, is_active);

CREATE TABLE IF NOT EXISTS platform_irp_config_audit_log (
    id UUID PRIMARY KEY,
    config_id UUID REFERENCES platform_irp_provider_config(id),
    provider VARCHAR(50) NOT NULL DEFAULT 'IRIS_IRP',
    environment VARCHAR(20) NOT NULL,
    action VARCHAR(50) NOT NULL,
    previous_approval_status VARCHAR(30),
    new_approval_status VARCHAR(30),
    actor_id UUID,
    actor_name VARCHAR(255),
    sanitized_details TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_platform_irp_audit_env_time
    ON platform_irp_config_audit_log (environment, created_at DESC);
