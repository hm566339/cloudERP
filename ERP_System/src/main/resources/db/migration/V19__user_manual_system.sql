-- System Default User Manual: Global Platform Folders, Nested Sub-folders, Manual Files & Company Clones
CREATE TABLE IF NOT EXISTS user_manual_folders (
    id UUID PRIMARY KEY,
    parent_id UUID NULL REFERENCES user_manual_folders(id) ON DELETE CASCADE,
    company_id UUID NULL,
    source_folder_id UUID NULL,
    module_key VARCHAR(60) NULL,
    name VARCHAR(120) NOT NULL,
    slug VARCHAR(140) NULL,
    description TEXT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    is_system_default BOOLEAN NOT NULL DEFAULT TRUE,
    is_published BOOLEAN NOT NULL DEFAULT TRUE,
    created_by_username VARCHAR(120) NULL,
    updated_by_username VARCHAR(120) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX IF NOT EXISTS idx_user_manual_folders_company
    ON user_manual_folders(company_id, is_deleted);
CREATE INDEX IF NOT EXISTS idx_user_manual_folders_parent
    ON user_manual_folders(parent_id, is_deleted);

CREATE TABLE IF NOT EXISTS user_manual_files (
    id UUID PRIMARY KEY,
    folder_id UUID NOT NULL REFERENCES user_manual_folders(id) ON DELETE CASCADE,
    company_id UUID NULL,
    source_file_id UUID NULL,
    title VARCHAR(200) NOT NULL,
    slug VARCHAR(220) NULL,
    summary TEXT NULL,
    content_markdown TEXT NOT NULL,
    module_path VARCHAR(255) NULL,
    sort_order INT NOT NULL DEFAULT 0,
    status VARCHAR(30) NOT NULL DEFAULT 'PUBLISHED',
    version INT NOT NULL DEFAULT 1,
    created_by_username VARCHAR(120) NULL,
    updated_by_username VARCHAR(120) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX IF NOT EXISTS idx_user_manual_files_folder
    ON user_manual_files(folder_id, is_deleted);
CREATE INDEX IF NOT EXISTS idx_user_manual_files_company
    ON user_manual_files(company_id, is_deleted);
