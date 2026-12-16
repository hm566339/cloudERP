-- V1_54: Add missing BaseEntity audit & soft-delete columns to irp_gstin_authorization and platform_irp_provider_config
-- Ensures full compatibility with Hibernate ddl-auto=validate without modifying V1_52 or V1_53.
-- Individual ALTER TABLE statements are compatible with both PostgreSQL and H2 PostgreSQL mode.

ALTER TABLE irp_gstin_authorization ADD COLUMN IF NOT EXISTS created_by_username VARCHAR(255);
ALTER TABLE irp_gstin_authorization ADD COLUMN IF NOT EXISTS updated_by_username VARCHAR(255);
ALTER TABLE irp_gstin_authorization ADD COLUMN IF NOT EXISTS is_deleted BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE irp_gstin_authorization ADD COLUMN IF NOT EXISTS deleted_by UUID;
ALTER TABLE irp_gstin_authorization ADD COLUMN IF NOT EXISTS deleted_by_username VARCHAR(255);
ALTER TABLE irp_gstin_authorization ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP;

ALTER TABLE platform_irp_provider_config ADD COLUMN IF NOT EXISTS created_by_username VARCHAR(255);
ALTER TABLE platform_irp_provider_config ADD COLUMN IF NOT EXISTS updated_by_username VARCHAR(255);
ALTER TABLE platform_irp_provider_config ADD COLUMN IF NOT EXISTS is_deleted BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE platform_irp_provider_config ADD COLUMN IF NOT EXISTS deleted_by UUID;
ALTER TABLE platform_irp_provider_config ADD COLUMN IF NOT EXISTS deleted_by_username VARCHAR(255);
ALTER TABLE platform_irp_provider_config ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP;
