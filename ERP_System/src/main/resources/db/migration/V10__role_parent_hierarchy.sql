-- Add self-referencing parent_role_id for tenant-scoped parent-child role hierarchy
ALTER TABLE role
    ADD COLUMN IF NOT EXISTS parent_role_id UUID REFERENCES role(id) ON DELETE SET NULL;

CREATE INDEX IF NOT EXISTS idx_role_company_parent
    ON role (company_id, parent_role_id);
