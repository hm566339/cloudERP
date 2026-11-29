-- =============================================================================
-- Migration: V8__create_automation_engine_foundation.sql
-- Description: Isolated database schema foundation for Enterprise Automation Engine
-- Module: workflow-service (automation)
-- Strictly additive. Does NOT modify or reference approval workflow tables.
-- =============================================================================

-- 1. Automation Workflows (Drafts, Metadata & Life-cycle)
CREATE TABLE IF NOT EXISTS automation_workflow (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    status VARCHAR(50) NOT NULL DEFAULT 'DRAFT', -- 'DRAFT', 'ACTIVE', 'INACTIVE', 'ARCHIVED'
    trigger_type VARCHAR(50) NOT NULL DEFAULT 'MANUAL', -- 'ERP_EVENT', 'WEBHOOK', 'SCHEDULE', 'MANUAL'
    trigger_config JSONB,
    draft_graph JSONB NOT NULL DEFAULT '{"nodes":[],"edges":[]}'::jsonb,
    published_version INT,
    version BIGINT NOT NULL DEFAULT 0,
    
    -- BaseEntity Audit fields
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    created_by_username VARCHAR(255),
    updated_by UUID,
    updated_by_username VARCHAR(255),
    is_deleted BOOLEAN NOT NULL DEFAULT false,
    deleted_by UUID,
    deleted_by_username VARCHAR(255),
    deleted_at TIMESTAMP WITH TIME ZONE,
    
    CONSTRAINT uq_auto_wf_company_name UNIQUE(company_id, name)
);

CREATE INDEX IF NOT EXISTS idx_auto_wf_tenant ON automation_workflow(company_id, status) WHERE is_deleted = false;
CREATE INDEX IF NOT EXISTS idx_auto_wf_draft_gin ON automation_workflow USING GIN (draft_graph);

-- 2. Published Immutable Workflow Versions (Version-pinned runtime graphs)
CREATE TABLE IF NOT EXISTS automation_workflow_version (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    workflow_id UUID NOT NULL REFERENCES automation_workflow(id) ON DELETE CASCADE,
    version_number INT NOT NULL,
    published_graph JSONB NOT NULL,
    trigger_type VARCHAR(50) NOT NULL,
    trigger_config JSONB,
    change_summary TEXT,
    published_by UUID,
    published_by_username VARCHAR(255),
    published_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT uq_auto_wf_version UNIQUE(workflow_id, version_number)
);

CREATE INDEX IF NOT EXISTS idx_auto_wf_version_lookup ON automation_workflow_version(workflow_id, version_number DESC);

-- 3. Automation Execution Instances (Durable Execution Metadata)
CREATE TABLE IF NOT EXISTS automation_execution (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    workflow_id UUID NOT NULL REFERENCES automation_workflow(id),
    workflow_version_id UUID REFERENCES automation_workflow_version(id),
    version_number INT NOT NULL,
    trigger_source VARCHAR(50) NOT NULL, -- 'MANUAL_TEST', 'WEBHOOK', 'ERP_EVENT', 'SCHEDULE'
    idempotency_key VARCHAR(255) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'QUEUED', -- 'QUEUED', 'RUNNING', 'COMPLETED', 'FAILED', 'CANCELLED', 'TIMED_OUT'
    trigger_payload JSONB,
    context_data JSONB NOT NULL DEFAULT '{}'::jsonb,
    error_message TEXT,
    started_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITH TIME ZONE,
    duration_ms BIGINT,
    version BIGINT NOT NULL DEFAULT 0,
    
    CONSTRAINT uq_auto_exec_idempotency UNIQUE(company_id, idempotency_key)
);

CREATE INDEX IF NOT EXISTS idx_auto_exec_tenant ON automation_execution(company_id, started_at DESC);
CREATE INDEX IF NOT EXISTS idx_auto_exec_workflow ON automation_execution(workflow_id, status);

-- 4. Automation Step Execution (Granular Node Audit & Payloads)
CREATE TABLE IF NOT EXISTS automation_step_execution (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    execution_id UUID NOT NULL REFERENCES automation_execution(id) ON DELETE CASCADE,
    node_id VARCHAR(100) NOT NULL,
    node_type VARCHAR(100) NOT NULL,
    node_name VARCHAR(255) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING', -- 'PENDING', 'RUNNING', 'COMPLETED', 'FAILED', 'SKIPPED'
    input_payload JSONB,
    output_payload JSONB,
    error_details TEXT,
    retry_count INT NOT NULL DEFAULT 0,
    started_at TIMESTAMP WITH TIME ZONE,
    completed_at TIMESTAMP WITH TIME ZONE,
    duration_ms BIGINT
);

CREATE INDEX IF NOT EXISTS idx_auto_step_exec_lookup ON automation_step_execution(execution_id, node_id);
CREATE INDEX IF NOT EXISTS idx_auto_step_tenant ON automation_step_execution(company_id, status);

-- 5. Branch Execution Coordination (Parallel Branching & Join Gates)
CREATE TABLE IF NOT EXISTS automation_branch_coordination (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    execution_id UUID NOT NULL REFERENCES automation_execution(id) ON DELETE CASCADE,
    join_node_id VARCHAR(100) NOT NULL,
    expected_branches INT NOT NULL,
    completed_branches INT NOT NULL DEFAULT 0,
    status VARCHAR(50) NOT NULL DEFAULT 'WAITING', -- 'WAITING', 'SATISFIED', 'FAILED'
    branch_outputs JSONB DEFAULT '{}'::jsonb,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    
    CONSTRAINT uq_auto_branch_coord UNIQUE(execution_id, join_node_id)
);

CREATE INDEX IF NOT EXISTS idx_auto_branch_coord ON automation_branch_coordination(execution_id, status);

-- 6. Inbound Webhook Endpoint Registry (Tenant-Scoped)
CREATE TABLE IF NOT EXISTS automation_webhook_endpoint (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    workflow_id UUID NOT NULL REFERENCES automation_workflow(id) ON DELETE CASCADE,
    endpoint_path VARCHAR(255) NOT NULL UNIQUE,
    secret_token VARCHAR(255) NOT NULL,
    http_method VARCHAR(20) NOT NULL DEFAULT 'POST',
    is_active BOOLEAN NOT NULL DEFAULT true,
    rate_limit_per_minute INT NOT NULL DEFAULT 60,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_auto_webhook_tenant ON automation_webhook_endpoint(company_id, is_active);

-- 7. Automation Schedules (Cron Triggers)
CREATE TABLE IF NOT EXISTS automation_schedule (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    workflow_id UUID NOT NULL REFERENCES automation_workflow(id) ON DELETE CASCADE,
    cron_expression VARCHAR(100) NOT NULL,
    timezone VARCHAR(50) NOT NULL DEFAULT 'UTC',
    is_active BOOLEAN NOT NULL DEFAULT true,
    last_run_at TIMESTAMP WITH TIME ZONE,
    next_run_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_auto_schedule_tenant ON automation_schedule(company_id, is_active);

-- 8. Automation Audit Trail Events
CREATE TABLE IF NOT EXISTS automation_audit_event (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    workflow_id UUID,
    execution_id UUID,
    event_type VARCHAR(100) NOT NULL, -- 'WORKFLOW_CREATED', 'WORKFLOW_UPDATED', 'WORKFLOW_PUBLISHED', etc.
    performed_by UUID NOT NULL,
    performed_by_username VARCHAR(255),
    action_summary VARCHAR(500) NOT NULL,
    details JSONB,
    ip_address VARCHAR(100),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_auto_audit_tenant ON automation_audit_event(company_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_auto_audit_wf ON automation_audit_event(workflow_id);

-- 9. Credential References (Pointers only; NO plaintext secrets stored)
CREATE TABLE IF NOT EXISTS automation_credential_ref (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    credential_name VARCHAR(255) NOT NULL,
    credential_type VARCHAR(50) NOT NULL, -- 'API_KEY_REF', 'BEARER_TOKEN_REF', 'BASIC_AUTH_REF', 'OAUTH2_REF'
    key_reference VARCHAR(255) NOT NULL, -- Environment alias or Vault key pointer
    description TEXT,
    is_active BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT uq_auto_cred_company_name UNIQUE(company_id, credential_name)
);

CREATE INDEX IF NOT EXISTS idx_auto_cred_tenant ON automation_credential_ref(company_id, is_active);
