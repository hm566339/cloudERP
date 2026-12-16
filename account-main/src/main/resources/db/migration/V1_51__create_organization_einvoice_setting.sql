-- Flyway Migration V1_51: Organization-level E-Invoice Enable/Disable setting (default OFF)
-- and separate Sandbox/Production provider config support per Company/GSTIN.

CREATE TABLE IF NOT EXISTS organization_einvoice_setting (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL UNIQUE,
    einvoice_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    version BIGINT NOT NULL DEFAULT 0,
    updated_by UUID,
    updated_by_name VARCHAR(150),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_org_einvoice_setting_org ON organization_einvoice_setting(organization_id);

-- Allow separate Sandbox and Production provider configurations per (company_id, gst_registration_id)
ALTER TABLE company_einvoice_config
    DROP CONSTRAINT IF EXISTS uq_company_einvoice_gstin;

ALTER TABLE company_einvoice_config
    ADD CONSTRAINT uq_company_einvoice_gstin_env UNIQUE (company_id, gst_registration_id, environment);
