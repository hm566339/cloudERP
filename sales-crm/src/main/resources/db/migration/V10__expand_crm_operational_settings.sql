-- Expand tenant and global CRM operational defaults
ALTER TABLE crm_company_setting
    ADD COLUMN IF NOT EXISTS tax_display_mode VARCHAR(20) NOT NULL DEFAULT 'EXCLUSIVE',
    ADD COLUMN IF NOT EXISTS max_sales_rep_discount_pct NUMERIC(5,2) NOT NULL DEFAULT 10.00,
    ADD COLUMN IF NOT EXISTS stale_deal_threshold_days INT NOT NULL DEFAULT 7,
    ADD COLUMN IF NOT EXISTS require_closed_lost_reason BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS hot_lead_score_threshold INT NOT NULL DEFAULT 75,
    ADD COLUMN IF NOT EXISTS follow_up_cadence_days INT NOT NULL DEFAULT 3,
    ADD COLUMN IF NOT EXISTS duplicate_lead_handling VARCHAR(30) NOT NULL DEFAULT 'MERGE_BY_CONTACT',
    ADD COLUMN IF NOT EXISTS default_lead_assignment_mode VARCHAR(30) NOT NULL DEFAULT 'ROUND_ROBIN_POOL',
    ADD COLUMN IF NOT EXISTS auto_create_opportunity_on_conversion BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS auto_schedule_stage_follow_up_tasks BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS working_timezone VARCHAR(64) NOT NULL DEFAULT 'Asia/Kolkata',
    ADD COLUMN IF NOT EXISTS notify_assignee_on_lead_or_task BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS activity_reminder_minutes_before INT NOT NULL DEFAULT 30;

ALTER TABLE system_crm_default_config
    ADD COLUMN IF NOT EXISTS tax_display_mode VARCHAR(20) NOT NULL DEFAULT 'EXCLUSIVE',
    ADD COLUMN IF NOT EXISTS max_sales_rep_discount_pct NUMERIC(5,2) NOT NULL DEFAULT 10.00,
    ADD COLUMN IF NOT EXISTS stale_deal_threshold_days INT NOT NULL DEFAULT 7,
    ADD COLUMN IF NOT EXISTS require_closed_lost_reason BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS hot_lead_score_threshold INT NOT NULL DEFAULT 75,
    ADD COLUMN IF NOT EXISTS follow_up_cadence_days INT NOT NULL DEFAULT 3,
    ADD COLUMN IF NOT EXISTS duplicate_lead_handling VARCHAR(30) NOT NULL DEFAULT 'MERGE_BY_CONTACT',
    ADD COLUMN IF NOT EXISTS default_lead_assignment_mode VARCHAR(30) NOT NULL DEFAULT 'ROUND_ROBIN_POOL',
    ADD COLUMN IF NOT EXISTS auto_create_opportunity_on_conversion BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS auto_schedule_stage_follow_up_tasks BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS working_timezone VARCHAR(64) NOT NULL DEFAULT 'Asia/Kolkata',
    ADD COLUMN IF NOT EXISTS notify_assignee_on_lead_or_task BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS activity_reminder_minutes_before INT NOT NULL DEFAULT 30;
