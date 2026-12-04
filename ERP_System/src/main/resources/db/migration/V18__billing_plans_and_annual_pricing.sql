-- V18: Seed canonical Mark2 ERP pricing plans (Trial, Basic, Pro, Enterprise),
-- add annual discount / billing cycle metadata, and enterprise inquiry capture.

ALTER TABLE subscription_plan
    ADD COLUMN IF NOT EXISTS billing_cycle VARCHAR(20) NOT NULL DEFAULT 'MONTHLY',
    ADD COLUMN IF NOT EXISTS annual_discount_pct NUMERIC(5,2) NOT NULL DEFAULT 15.00,
    ADD COLUMN IF NOT EXISTS feature_flags_json TEXT,
    ADD COLUMN IF NOT EXISTS sort_order INT NOT NULL DEFAULT 0;

ALTER TABLE subscription
    ADD COLUMN IF NOT EXISTS billing_cycle VARCHAR(20) DEFAULT 'MONTHLY';

CREATE TABLE IF NOT EXISTS enterprise_inquiries (
    id UUID PRIMARY KEY,
    full_name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL,
    phone VARCHAR(30),
    company_name VARCHAR(255) NOT NULL,
    companies_count INT,
    users_count INT,
    notes TEXT,
    status VARCHAR(30) NOT NULL DEFAULT 'NEW',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Seed / update canonical Mark2 ERP plans idempotently
INSERT INTO subscription_plan (
    id, code, name, description, duration_days, max_users, max_companies, max_users_per_company,
    price, currency, active, deleted, is_trial, billing_cycle, annual_discount_pct, feature_flags_json, sort_order,
    created_at, updated_at
)
VALUES
(
    '11111111-1111-4111-8111-000000000001',
    '30_DAY_FREE_TRIAL',
    '30-Day Free Trial',
    'Full enterprise capabilities for evaluation with zero risk.',
    30, 10, 4, 10,
    0.0000, 'INR', TRUE, FALSE, TRUE, 'TRIAL', 0.00,
    '{"modules":["ACCOUNT","CRM","INVENTORY","WORKFLOW","COMMUNICATION"],"gstReports":true,"multiWarehouse":true,"manufacturing":false,"customRoleMatrix":true}',
    1,
    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),
(
    '11111111-1111-4111-8111-000000000002',
    'BASIC',
    'Basic Plan',
    'Essential financial accounting and ledger tools for small business.',
    30, 5, 1, 5,
    999.0000, 'INR', TRUE, FALSE, FALSE, 'MONTHLY', 15.00,
    '{"modules":["ACCOUNT"],"gstReports":false,"multiWarehouse":false,"manufacturing":false,"customRoleMatrix":false}',
    2,
    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),
(
    '11111111-1111-4111-8111-000000000003',
    'PRO',
    'Pro Plan',
    'Complete operational suite for fast-growing multi-warehouse companies.',
    30, 25, 5, 25,
    2999.0000, 'INR', TRUE, FALSE, FALSE, 'MONTHLY', 15.00,
    '{"modules":["ACCOUNT","CRM","INVENTORY","WORKFLOW","COMMUNICATION"],"gstReports":true,"multiWarehouse":true,"manufacturing":false,"customRoleMatrix":true}',
    3,
    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),
(
    '11111111-1111-4111-8111-000000000004',
    'ENTERPRISE',
    'Enterprise Plan',
    'High-scale multi-company ERP with dedicated holding hierarchy and manufacturing.',
    365, 50, 10, 50,
    19999.0000, 'INR', TRUE, FALSE, FALSE, 'ANNUAL', 0.00,
    '{"modules":["ACCOUNT","CRM","INVENTORY","MANUFACTURING","WORKFLOW","COMMUNICATION"],"gstReports":true,"multiWarehouse":true,"manufacturing":true,"customRoleMatrix":true,"customBranding":true,"consolidatedReporting":true}',
    4,
    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
)
ON CONFLICT (code) DO UPDATE SET
    name = EXCLUDED.name,
    description = EXCLUDED.description,
    duration_days = EXCLUDED.duration_days,
    max_users = EXCLUDED.max_users,
    max_companies = EXCLUDED.max_companies,
    max_users_per_company = EXCLUDED.max_users_per_company,
    price = EXCLUDED.price,
    currency = EXCLUDED.currency,
    active = TRUE,
    deleted = FALSE,
    is_trial = EXCLUDED.is_trial,
    billing_cycle = EXCLUDED.billing_cycle,
    annual_discount_pct = EXCLUDED.annual_discount_pct,
    feature_flags_json = EXCLUDED.feature_flags_json,
    sort_order = EXCLUDED.sort_order,
    updated_at = CURRENT_TIMESTAMP;
