-- Grant all active HR module permissions to SALES_HEAD roles and template (idempotent)
INSERT INTO role_permission (role_id, feature_permission_id, created_at, updated_at)
SELECT r.id, fp.id, NOW(), NOW()
FROM role r
CROSS JOIN feature_permission fp
JOIN feature f ON f.id = fp.feature_id
WHERE UPPER(r.name) = 'SALES_HEAD'
  AND fp.active = TRUE
  AND f.active = TRUE
  AND UPPER(f.module_name) IN ('HR', 'HRMS', 'HUMAN_RESOURCES')
ON CONFLICT (role_id, feature_permission_id) DO NOTHING;

INSERT INTO system_role_template_permission (id, system_role_template_id, permission_id)
SELECT gen_random_uuid(), t.id, fp.id
FROM system_role_template t
CROSS JOIN feature_permission fp
JOIN feature f ON f.id = fp.feature_id
WHERE UPPER(t.template_key) = 'SALES_HEAD'
  AND fp.active = TRUE
  AND f.active = TRUE
  AND UPPER(f.module_name) IN ('HR', 'HRMS', 'HUMAN_RESOURCES')
ON CONFLICT (system_role_template_id, permission_id) DO NOTHING;
