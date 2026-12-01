-- =============================================================================
-- Migration: V10__add_system_templates_to_automation_workflow.sql
-- Description: Support SystemAdmin global default AutomationWorkflow templates
--              and idempotent per-company cloning/provisioning.
-- Module: workflow-service (automation)
-- =============================================================================

ALTER TABLE automation_workflow
    ALTER COLUMN company_id DROP NOT NULL;

ALTER TABLE automation_workflow
    ADD COLUMN IF NOT EXISTS is_system_template BOOLEAN NOT NULL DEFAULT false,
    ADD COLUMN IF NOT EXISTS template_key VARCHAR(128),
    ADD COLUMN IF NOT EXISTS source_template_id UUID REFERENCES automation_workflow(id) ON DELETE SET NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_auto_wf_system_template_key
    ON automation_workflow (template_key)
    WHERE is_system_template = true AND template_key IS NOT NULL AND is_deleted = false;

CREATE UNIQUE INDEX IF NOT EXISTS uq_auto_wf_company_template_key
    ON automation_workflow (company_id, template_key)
    WHERE company_id IS NOT NULL AND is_system_template = false AND template_key IS NOT NULL AND is_deleted = false;

CREATE INDEX IF NOT EXISTS idx_auto_wf_system_templates
    ON automation_workflow (is_system_template, status)
    WHERE is_deleted = false;

CREATE INDEX IF NOT EXISTS idx_auto_wf_source_template
    ON automation_workflow (source_template_id)
    WHERE source_template_id IS NOT NULL AND is_deleted = false;
