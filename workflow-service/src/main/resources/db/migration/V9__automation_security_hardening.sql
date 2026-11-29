-- =============================================================================
-- Migration: V9__automation_security_hardening.sql
-- Description: Automation webhook secret column widening for AES-256-GCM ciphertext
-- Module: workflow-service (automation engine)
-- Strictly additive. Does NOT modify or reference approval workflow tables.
-- =============================================================================

ALTER TABLE automation_webhook_endpoint 
    ALTER COLUMN secret_token TYPE VARCHAR(1024);
