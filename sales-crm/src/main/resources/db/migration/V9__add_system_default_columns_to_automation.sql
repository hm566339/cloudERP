-- Add system-default tracking columns for Round-Robin Pools and Automation Rules
ALTER TABLE crm_round_robin_pool
    ADD COLUMN IF NOT EXISTS is_default BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS is_system_default BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE crm_automation_rule
    ADD COLUMN IF NOT EXISTS is_system_default BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS template_key VARCHAR(100);

CREATE UNIQUE INDEX IF NOT EXISTS uq_crm_auto_rule_company_template_key
    ON crm_automation_rule (company_id, template_key)
    WHERE template_key IS NOT NULL AND is_deleted = FALSE;
