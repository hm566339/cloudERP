-- Phase 2: IRIS IRP GSTIN Authorization & Onboarding Audit Foundation
-- Note: No OTP, plaintext passwords, or raw tokens are stored.

CREATE TABLE IF NOT EXISTS irp_gstin_authorization (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    company_id UUID NOT NULL REFERENCES company(id),
    gst_registration_id UUID NOT NULL REFERENCES gst_registration(id),
    provider VARCHAR(50) NOT NULL DEFAULT 'IRIS_IRP',
    environment VARCHAR(20) NOT NULL DEFAULT 'SANDBOX',
    authorization_status VARCHAR(30) NOT NULL DEFAULT 'NOT_STARTED',
    irp_api_username VARCHAR(100),
    encrypted_irp_api_password TEXT,
    api_access_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    authorized_at TIMESTAMP,
    expires_at TIMESTAMP,
    last_otp_sent_at TIMESTAMP,
    token_expires_at TIMESTAMP,
    last_error_code VARCHAR(50),
    last_error_message TEXT,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    updated_by UUID,
    CONSTRAINT uq_irp_auth_company_gstin_provider_env UNIQUE (company_id, gst_registration_id, provider, environment)
);

CREATE INDEX IF NOT EXISTS idx_irp_auth_org_company
    ON irp_gstin_authorization (organization_id, company_id);

CREATE INDEX IF NOT EXISTS idx_irp_auth_gstin_env
    ON irp_gstin_authorization (gst_registration_id, environment);

CREATE TABLE IF NOT EXISTS irp_onboarding_audit_log (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    company_id UUID NOT NULL,
    gst_registration_id UUID NOT NULL,
    authorization_id UUID REFERENCES irp_gstin_authorization(id),
    provider VARCHAR(50) NOT NULL DEFAULT 'IRIS_IRP',
    environment VARCHAR(20) NOT NULL,
    action VARCHAR(50) NOT NULL,
    previous_status VARCHAR(30),
    new_status VARCHAR(30),
    actor_id UUID,
    actor_name VARCHAR(255),
    sanitized_details TEXT,
    error_code VARCHAR(50),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_irp_audit_company_gstin
    ON irp_onboarding_audit_log (company_id, gst_registration_id, created_at DESC);
