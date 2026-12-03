-- =============================================================================
-- Migration: V14__seed_inventory_template_folder.sql
-- Description: Seed Inventory built-in system folder for Global Automation Templates.
-- Module: workflow-service (automation)
-- =============================================================================

INSERT INTO automation_template_folder (id, name, parent_folder_id, display_order, is_system_folder, created_by_username, updated_by_username)
SELECT '10000000-0000-0000-0000-000000000008'::uuid, 'Inventory', NULL, 48, TRUE, 'system-seed', 'system-seed'
WHERE NOT EXISTS (
    SELECT 1 FROM automation_template_folder WHERE parent_folder_id IS NULL AND LOWER(name) = 'inventory' AND is_deleted = FALSE
);
