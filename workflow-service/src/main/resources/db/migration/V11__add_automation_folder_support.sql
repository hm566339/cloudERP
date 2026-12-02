-- =============================================================================
-- Migration: V11__add_automation_folder_support.sql
-- Description: Multi-tenant folder persistence for Automation Studio workflows
--              and custom per-company folders.
-- Module: workflow-service (automation)
-- =============================================================================

ALTER TABLE automation_workflow
    ADD COLUMN IF NOT EXISTS folder_name VARCHAR(100);

CREATE INDEX IF NOT EXISTS idx_auto_wf_company_folder
    ON automation_workflow (company_id, folder_name)
    WHERE is_deleted = false;

CREATE TABLE IF NOT EXISTS automation_folder (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL,
    name VARCHAR(100) NOT NULL,
    created_by UUID,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_auto_folder_company_name UNIQUE (company_id, name)
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_auto_folder_company_name_lower
    ON automation_folder (company_id, LOWER(name));
