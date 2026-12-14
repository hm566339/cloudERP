-- ==============================================================================
-- V8: HR Cost Centers Master Table
-- ==============================================================================

CREATE TABLE IF NOT EXISTS cost_centers (
    id          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id  UUID         NOT NULL,
    code        VARCHAR(30)  NOT NULL,
    name        VARCHAR(150) NOT NULL,
    description TEXT,
    is_active   BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted  BOOLEAN      NOT NULL DEFAULT FALSE
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_hrms_cost_center_company_code
    ON cost_centers (company_id, code)
    WHERE is_deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_hrms_cost_centers_company
    ON cost_centers (company_id, is_deleted);
