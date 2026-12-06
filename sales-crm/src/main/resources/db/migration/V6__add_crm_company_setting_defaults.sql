-- Additive system default columns for crm_company_setting
ALTER TABLE crm_company_setting
    ADD COLUMN IF NOT EXISTS default_owner_user_id uuid,
    ADD COLUMN IF NOT EXISTS default_round_robin_pool_id uuid,
    ADD COLUMN IF NOT EXISTS lead_qualification_score_threshold integer NOT NULL DEFAULT 50,
    ADD COLUMN IF NOT EXISTS auto_convert_on_approval boolean NOT NULL DEFAULT true;
