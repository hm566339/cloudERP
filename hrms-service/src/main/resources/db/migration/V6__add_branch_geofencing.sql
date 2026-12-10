-- =============================================================================
-- Migration: V6__add_branch_geofencing.sql
-- Description: Add branch/factory geofencing coordinates & radius, company
--              geofencing settings, employee exemption flag, and punch GPS fields.
-- =============================================================================

ALTER TABLE branches
    ADD COLUMN IF NOT EXISTS latitude DOUBLE PRECISION,
    ADD COLUMN IF NOT EXISTS longitude DOUBLE PRECISION,
    ADD COLUMN IF NOT EXISTS geofence_radius_meters INTEGER DEFAULT 150;

ALTER TABLE hr_company_settings
    ADD COLUMN IF NOT EXISTS geofencing_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS default_geofence_radius_meters INTEGER NOT NULL DEFAULT 150;

ALTER TABLE employees
    ADD COLUMN IF NOT EXISTS geofence_exempt BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE attendance_punches
    ADD COLUMN IF NOT EXISTS latitude DOUBLE PRECISION,
    ADD COLUMN IF NOT EXISTS longitude DOUBLE PRECISION,
    ADD COLUMN IF NOT EXISTS accuracy_meters DOUBLE PRECISION,
    ADD COLUMN IF NOT EXISTS distance_meters DOUBLE PRECISION,
    ADD COLUMN IF NOT EXISTS geofence_status VARCHAR(32);
