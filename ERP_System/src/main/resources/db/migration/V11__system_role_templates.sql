-- Global System Default Role Templates (platform-wide, cloned to companies on onboarding & sync-all)
CREATE TABLE IF NOT EXISTS system_role_template (
    id UUID PRIMARY KEY,
    template_key VARCHAR(100) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL UNIQUE,
    description VARCHAR(500),
    parent_template_id UUID REFERENCES system_role_template(id) ON DELETE SET NULL,
    is_system_template BOOLEAN NOT NULL DEFAULT TRUE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by_username VARCHAR(100),
    created_at TIMESTAMP,
    updated_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sys_role_tpl_parent
    ON system_role_template (parent_template_id);

CREATE INDEX IF NOT EXISTS idx_sys_role_tpl_active
    ON system_role_template (is_active);

CREATE TABLE IF NOT EXISTS system_role_template_permission (
    id UUID PRIMARY KEY,
    system_role_template_id UUID NOT NULL REFERENCES system_role_template(id) ON DELETE CASCADE,
    permission_id UUID NOT NULL REFERENCES feature_permission(id) ON DELETE CASCADE,
    CONSTRAINT uk_sys_role_tpl_perm UNIQUE (system_role_template_id, permission_id)
);

CREATE INDEX IF NOT EXISTS idx_sys_role_tpl_perm_tpl
    ON system_role_template_permission (system_role_template_id);
