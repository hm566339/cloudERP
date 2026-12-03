-- =============================================================================
-- Migration: V12__automation_template_folders.sql
-- Description: Global SystemAdmin Automation Template Folders with hierarchy
--              (parent_folder_id) and optional folder_id link on automation_workflow.
-- Module: workflow-service (automation)
-- =============================================================================

CREATE TABLE IF NOT EXISTS automation_template_folder (
    id UUID PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    parent_folder_id UUID REFERENCES automation_template_folder(id),
    display_order INTEGER NOT NULL DEFAULT 0,
    is_system_folder BOOLEAN NOT NULL DEFAULT FALSE,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    created_by_username VARCHAR(255),
    updated_by UUID,
    updated_by_username VARCHAR(255),
    deleted_by UUID,
    deleted_by_username VARCHAR(255),
    deleted_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_auto_tpl_folder_parent
    ON automation_template_folder (parent_folder_id)
    WHERE is_deleted = false;

CREATE UNIQUE INDEX IF NOT EXISTS uq_auto_tpl_folder_parent_name
    ON automation_template_folder (
        COALESCE(parent_folder_id, '00000000-0000-0000-0000-000000000000'::uuid),
        LOWER(name)
    )
    WHERE is_deleted = false;

ALTER TABLE automation_workflow
    ADD COLUMN IF NOT EXISTS folder_id UUID;

CREATE INDEX IF NOT EXISTS idx_auto_wf_folder_id
    ON automation_workflow (folder_id)
    WHERE is_deleted = false;

-- Seed default built-in system folders idempotently
INSERT INTO automation_template_folder (id, name, parent_folder_id, display_order, is_system_folder, created_by_username, updated_by_username)
SELECT '10000000-0000-0000-0000-000000000001'::uuid, 'Sales', NULL, 10, TRUE, 'system-seed', 'system-seed'
WHERE NOT EXISTS (
    SELECT 1 FROM automation_template_folder WHERE parent_folder_id IS NULL AND LOWER(name) = 'sales' AND is_deleted = FALSE
);

INSERT INTO automation_template_folder (id, name, parent_folder_id, display_order, is_system_folder, created_by_username, updated_by_username)
SELECT '10000000-0000-0000-0000-000000000002'::uuid, 'Purchase', NULL, 20, TRUE, 'system-seed', 'system-seed'
WHERE NOT EXISTS (
    SELECT 1 FROM automation_template_folder WHERE parent_folder_id IS NULL AND LOWER(name) = 'purchase' AND is_deleted = FALSE
);

INSERT INTO automation_template_folder (id, name, parent_folder_id, display_order, is_system_folder, created_by_username, updated_by_username)
SELECT '10000000-0000-0000-0000-000000000003'::uuid, 'Expenses', NULL, 30, TRUE, 'system-seed', 'system-seed'
WHERE NOT EXISTS (
    SELECT 1 FROM automation_template_folder WHERE parent_folder_id IS NULL AND LOWER(name) = 'expenses' AND is_deleted = FALSE
);

INSERT INTO automation_template_folder (id, name, parent_folder_id, display_order, is_system_folder, created_by_username, updated_by_username)
SELECT '10000000-0000-0000-0000-000000000004'::uuid, 'Account', NULL, 40, TRUE, 'system-seed', 'system-seed'
WHERE NOT EXISTS (
    SELECT 1 FROM automation_template_folder WHERE parent_folder_id IS NULL AND LOWER(name) = 'account' AND is_deleted = FALSE
);

INSERT INTO automation_template_folder (id, name, parent_folder_id, display_order, is_system_folder, created_by_username, updated_by_username)
SELECT '10000000-0000-0000-0000-000000000005'::uuid, 'CRM', NULL, 50, TRUE, 'system-seed', 'system-seed'
WHERE NOT EXISTS (
    SELECT 1 FROM automation_template_folder WHERE parent_folder_id IS NULL AND LOWER(name) = 'crm' AND is_deleted = FALSE
);

INSERT INTO automation_template_folder (id, name, parent_folder_id, display_order, is_system_folder, created_by_username, updated_by_username)
SELECT '10000000-0000-0000-0000-000000000006'::uuid, 'General', NULL, 60, TRUE, 'system-seed', 'system-seed'
WHERE NOT EXISTS (
    SELECT 1 FROM automation_template_folder WHERE parent_folder_id IS NULL AND LOWER(name) = 'general' AND is_deleted = FALSE
);

-- Backfill folder_id on existing system templates where folder_name matches
UPDATE automation_workflow w
SET folder_id = f.id
FROM automation_template_folder f
WHERE w.is_system_template = TRUE
  AND w.is_deleted = FALSE
  AND w.folder_id IS NULL
  AND f.parent_folder_id IS NULL
  AND f.is_deleted = FALSE
  AND LOWER(COALESCE(w.folder_name, 'General')) = LOWER(f.name);
