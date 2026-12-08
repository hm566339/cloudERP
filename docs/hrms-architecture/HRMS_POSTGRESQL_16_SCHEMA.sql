-- ==============================================================================
-- V1: HRMS PostgreSQL 16 Extensions and Enums
-- Target DB: hrms_db (PostgreSQL 16)
-- ==============================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;
CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TYPE employment_type_enum AS ENUM ('FULL_TIME', 'PART_TIME', 'CONTRACT', 'INTERN', 'CONSULTANT');
CREATE TYPE employee_status_enum AS ENUM ('ACTIVE', 'PROBATION', 'NOTICE_PERIOD', 'RESIGNED', 'TERMINATED', 'INACTIVE');
CREATE TYPE attendance_status_enum AS ENUM ('PRESENT', 'ABSENT', 'HALF_DAY', 'LATE', 'LEAVE', 'WEEKLY_OFF', 'HOLIDAY', 'WORK_FROM_HOME');
CREATE TYPE punch_type_enum AS ENUM ('IN', 'OUT', 'AUTO');
CREATE TYPE punch_source_enum AS ENUM ('FACE_CAMERA', 'BIOMETRIC', 'WEB_ESS', 'MOBILE_ESS', 'MANUAL');
CREATE TYPE face_verification_status_enum AS ENUM ('MATCHED', 'UNREGISTERED', 'SPOOF_REJECTED', 'LOW_QUALITY', 'DUPLICATE_IGNORED', 'CONSENT_WITHDRAWN', 'ERROR');
CREATE TYPE biometric_connection_mode_enum AS ENUM ('API_POLL', 'PUSH_WEBHOOK', 'SDK_BRIDGE', 'CSV_IMPORT');
CREATE TYPE device_status_enum AS ENUM ('ONLINE', 'OFFLINE', 'ERROR', 'MAINTENANCE');
CREATE TYPE approval_status_enum AS ENUM ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED');
CREATE TYPE holiday_type_enum AS ENUM ('NATIONAL', 'REGIONAL', 'COMPANY', 'OPTIONAL');
CREATE TYPE salary_component_type_enum AS ENUM ('EARNING', 'DEDUCTION', 'EMPLOYER_CONTRIBUTION');
CREATE TYPE statutory_rule_type_enum AS ENUM ('PF', 'ESI', 'PROFESSIONAL_TAX', 'TDS', 'LWF', 'GRATUITY');
CREATE TYPE payroll_run_type_enum AS ENUM ('REGULAR', 'OFF_CYCLE', 'BONUS', 'FNF_SETTLEMENT', 'ADJUSTMENT');
CREATE TYPE payroll_run_status_enum AS ENUM ('DRAFT', 'PROCESSING', 'PENDING_APPROVAL', 'APPROVED', 'PAID', 'CANCELLED');
CREATE TYPE payment_status_enum AS ENUM ('PENDING', 'PAID', 'ON_HOLD', 'FAILED');
CREATE TYPE outbox_status_enum AS ENUM ('PENDING', 'PROCESSING', 'PROCESSED', 'FAILED', 'DEAD_LETTER');
CREATE TYPE integration_sync_status_enum AS ENUM ('NOT_STARTED', 'PENDING', 'SYNCED', 'FAILED', 'REVERSED');
CREATE TYPE posting_type_enum AS ENUM ('ORIGINAL', 'REVERSAL', 'ADJUSTMENT');
CREATE TYPE leave_ledger_tx_type_enum AS ENUM ('ANNUAL_ALLOCATION', 'ACCRUAL', 'PENDING_RESERVE', 'PENDING_RELEASE', 'USAGE', 'CANCELLATION_REVERSAL', 'ADJUSTMENT', 'CARRY_FORWARD', 'ENCASHMENT');
-- ==============================================================================
-- V2: HRMS Core Tables, Composite Unique Keys & Multi-Tenant Composite FKs
-- Target DB: hrms_db (PostgreSQL 16)
-- Zero cross-database foreign keys; external service IDs documented via COMMENT.
-- ==============================================================================

-- A. ORGANIZATION & EMPLOYEE MANAGEMENT
CREATE TABLE branches (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    organization_id UUID,
    inventory_warehouse_id UUID,
    code VARCHAR(30) NOT NULL,
    name VARCHAR(150) NOT NULL,
    address_line1 VARCHAR(255),
    address_line2 VARCHAR(255),
    city VARCHAR(100),
    state VARCHAR(100),
    country VARCHAR(100) DEFAULT 'India',
    postal_code VARCHAR(20),
    phone VARCHAR(30),
    email VARCHAR(150),
    timezone VARCHAR(64) NOT NULL DEFAULT 'Asia/Kolkata',
    is_head_office BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    updated_by UUID,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_hrms_branch_company_id UNIQUE (company_id, id)
);
COMMENT ON COLUMN branches.company_id IS 'External ref -> ERP_System (sso.company.id)';
COMMENT ON COLUMN branches.inventory_warehouse_id IS 'External ref -> inventory (inventory.warehouse.id)';

CREATE TABLE departments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    branch_id UUID,
    parent_department_id UUID,
    head_employee_id UUID,
    account_cost_center_id UUID,
    code VARCHAR(30) NOT NULL,
    name VARCHAR(150) NOT NULL,
    description TEXT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    updated_by UUID,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_hrms_dept_company_id UNIQUE (company_id, id),
    CONSTRAINT fk_dept_branch FOREIGN KEY (company_id, branch_id) REFERENCES branches(company_id, id),
    CONSTRAINT fk_dept_parent FOREIGN KEY (company_id, parent_department_id) REFERENCES departments(company_id, id)
);
COMMENT ON COLUMN departments.account_cost_center_id IS 'External ref -> account-main (gl_journal_line.cost_center_id)';

CREATE TABLE designations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    department_id UUID,
    code VARCHAR(30) NOT NULL,
    title VARCHAR(150) NOT NULL,
    grade_level INTEGER NOT NULL DEFAULT 1,
    description TEXT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    updated_by UUID,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_hrms_desig_company_id UNIQUE (company_id, id),
    CONSTRAINT fk_desig_dept FOREIGN KEY (company_id, department_id) REFERENCES departments(company_id, id)
);

CREATE TABLE shifts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    code VARCHAR(30) NOT NULL,
    name VARCHAR(120) NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    grace_minutes INTEGER NOT NULL DEFAULT 15,
    half_day_hours NUMERIC(5,2) NOT NULL DEFAULT 4.00,
    full_day_hours NUMERIC(5,2) NOT NULL DEFAULT 8.00,
    break_minutes INTEGER NOT NULL DEFAULT 60,
    weekly_off_days VARCHAR(60) NOT NULL DEFAULT 'SUNDAY',
    is_night_shift BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_hrms_shift_company_id UNIQUE (company_id, id)
);

CREATE TABLE employees (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    organization_id UUID,
    auth_user_id UUID,
    employee_code VARCHAR(40) NOT NULL,
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100),
    full_name VARCHAR(200) NOT NULL,
    work_email VARCHAR(150) NOT NULL,
    phone VARCHAR(30),
    employment_type employment_type_enum NOT NULL DEFAULT 'FULL_TIME',
    status employee_status_enum NOT NULL DEFAULT 'ACTIVE',
    joining_date DATE NOT NULL,
    confirmation_date DATE,
    resignation_date DATE,
    termination_date DATE,
    last_working_date DATE,
    exit_reason TEXT,
    branch_id UUID,
    department_id UUID,
    designation_id UUID,
    reporting_manager_id UUID,
    default_shift_id UUID,
    pan_encrypted TEXT,
    aadhaar_last4 VARCHAR(4),
    uan_number VARCHAR(30),
    esic_number VARCHAR(30),
    bank_name VARCHAR(120),
    bank_account_encrypted TEXT,
    bank_ifsc VARCHAR(20),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    updated_by UUID,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_hrms_emp_company_id UNIQUE (company_id, id),
    CONSTRAINT fk_emp_branch FOREIGN KEY (company_id, branch_id) REFERENCES branches(company_id, id),
    CONSTRAINT fk_emp_dept FOREIGN KEY (company_id, department_id) REFERENCES departments(company_id, id),
    CONSTRAINT fk_emp_desig FOREIGN KEY (company_id, designation_id) REFERENCES designations(company_id, id),
    CONSTRAINT fk_emp_mgr FOREIGN KEY (company_id, reporting_manager_id) REFERENCES employees(company_id, id),
    CONSTRAINT fk_emp_shift FOREIGN KEY (company_id, default_shift_id) REFERENCES shifts(company_id, id)
);
COMMENT ON COLUMN employees.auth_user_id IS 'External ref -> ERP_System (sso."user".id)';

ALTER TABLE departments
    ADD CONSTRAINT fk_dept_head_emp FOREIGN KEY (company_id, head_employee_id)
    REFERENCES employees(company_id, id) DEFERRABLE INITIALLY DEFERRED;

CREATE TABLE employee_profiles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    employee_id UUID NOT NULL,
    personal_email VARCHAR(150),
    date_of_birth DATE,
    gender VARCHAR(20),
    marital_status VARCHAR(30),
    blood_group VARCHAR(10),
    nationality VARCHAR(60) DEFAULT 'Indian',
    current_address_json JSONB,
    permanent_address_json JSONB,
    profile_photo_url TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_hrms_emp_profile_company_id UNIQUE (company_id, id),
    CONSTRAINT uq_hrms_emp_profile_emp UNIQUE (company_id, employee_id),
    CONSTRAINT fk_emp_profile_emp FOREIGN KEY (company_id, employee_id) REFERENCES employees(company_id, id) ON DELETE CASCADE
);

CREATE TABLE employee_emergency_contacts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    employee_id UUID NOT NULL,
    contact_name VARCHAR(120) NOT NULL,
    relationship VARCHAR(60) NOT NULL,
    phone VARCHAR(30) NOT NULL,
    alternate_phone VARCHAR(30),
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_emp_ec_emp FOREIGN KEY (company_id, employee_id) REFERENCES employees(company_id, id) ON DELETE CASCADE
);

CREATE TABLE employee_documents (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    employee_id UUID NOT NULL,
    document_type VARCHAR(60) NOT NULL,
    title VARCHAR(150) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    storage_key VARCHAR(255) NOT NULL,
    content_type VARCHAR(120),
    file_size BIGINT,
    expiry_date DATE,
    is_verified BOOLEAN NOT NULL DEFAULT FALSE,
    verified_by UUID,
    verified_at TIMESTAMPTZ,
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_emp_doc_emp FOREIGN KEY (company_id, employee_id) REFERENCES employees(company_id, id) ON DELETE CASCADE
);

CREATE TABLE employee_employment_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    employee_id UUID NOT NULL,
    event_type VARCHAR(50) NOT NULL,
    effective_date DATE NOT NULL,
    from_branch_id UUID,
    to_branch_id UUID,
    from_department_id UUID,
    to_department_id UUID,
    from_designation_id UUID,
    to_designation_id UUID,
    remarks TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    CONSTRAINT fk_emp_hist_emp FOREIGN KEY (company_id, employee_id) REFERENCES employees(company_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_emp_hist_from_br FOREIGN KEY (company_id, from_branch_id) REFERENCES branches(company_id, id),
    CONSTRAINT fk_emp_hist_to_br FOREIGN KEY (company_id, to_branch_id) REFERENCES branches(company_id, id),
    CONSTRAINT fk_emp_hist_from_dept FOREIGN KEY (company_id, from_department_id) REFERENCES departments(company_id, id),
    CONSTRAINT fk_emp_hist_to_dept FOREIGN KEY (company_id, to_department_id) REFERENCES departments(company_id, id),
    CONSTRAINT fk_emp_hist_from_desig FOREIGN KEY (company_id, from_designation_id) REFERENCES designations(company_id, id),
    CONSTRAINT fk_emp_hist_to_desig FOREIGN KEY (company_id, to_designation_id) REFERENCES designations(company_id, id)
);

-- B. SHIFTS & ATTENDANCE
CREATE TABLE employee_shifts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    employee_id UUID NOT NULL,
    shift_id UUID NOT NULL,
    effective_from DATE NOT NULL,
    effective_to DATE,
    is_primary BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_emp_shift_emp FOREIGN KEY (company_id, employee_id) REFERENCES employees(company_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_emp_shift_shift FOREIGN KEY (company_id, shift_id) REFERENCES shifts(company_id, id)
);

CREATE TABLE attendance_records (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    employee_id UUID NOT NULL,
    attendance_date DATE NOT NULL,
    branch_id UUID,
    shift_id UUID,
    shift_start_at TIMESTAMPTZ,
    shift_end_at TIMESTAMPTZ,
    status attendance_status_enum NOT NULL DEFAULT 'PRESENT',
    check_in_time TIMESTAMPTZ,
    check_out_time TIMESTAMPTZ,
    total_punch_count INTEGER NOT NULL DEFAULT 0,
    is_missing_punch BOOLEAN NOT NULL DEFAULT FALSE,
    working_hours NUMERIC(6,2) NOT NULL DEFAULT 0.00,
    overtime_hours NUMERIC(6,2) NOT NULL DEFAULT 0.00,
    late_minutes INTEGER NOT NULL DEFAULT 0,
    early_departure_minutes INTEGER NOT NULL DEFAULT 0,
    check_in_source punch_source_enum,
    check_out_source punch_source_enum,
    is_locked BOOLEAN NOT NULL DEFAULT FALSE,
    remarks TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    updated_by UUID,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_hrms_att_company_id UNIQUE (company_id, id),
    CONSTRAINT fk_att_emp FOREIGN KEY (company_id, employee_id) REFERENCES employees(company_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_att_branch FOREIGN KEY (company_id, branch_id) REFERENCES branches(company_id, id),
    CONSTRAINT fk_att_shift FOREIGN KEY (company_id, shift_id) REFERENCES shifts(company_id, id)
);

CREATE TABLE attendance_punches (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    employee_id UUID NOT NULL,
    attendance_record_id UUID,
    branch_id UUID,
    punch_time TIMESTAMPTZ NOT NULL,
    punch_type punch_type_enum NOT NULL DEFAULT 'AUTO',
    punch_sequence INTEGER NOT NULL DEFAULT 1,
    source punch_source_enum NOT NULL,
    idempotency_key VARCHAR(128) NOT NULL,
    is_duplicate_ignored BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_hrms_punch_company_id UNIQUE (company_id, id),
    CONSTRAINT uq_hrms_punch_idempotency UNIQUE (company_id, idempotency_key),
    CONSTRAINT fk_punch_emp FOREIGN KEY (company_id, employee_id) REFERENCES employees(company_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_punch_att FOREIGN KEY (company_id, attendance_record_id) REFERENCES attendance_records(company_id, id),
    CONSTRAINT fk_punch_branch FOREIGN KEY (company_id, branch_id) REFERENCES branches(company_id, id)
);

CREATE TABLE attendance_corrections (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    employee_id UUID NOT NULL,
    attendance_record_id UUID,
    workflow_transaction_id UUID,
    workflow_status VARCHAR(40),
    workflow_last_synced_at TIMESTAMPTZ,
    attendance_date DATE NOT NULL,
    requested_check_in TIMESTAMPTZ,
    requested_check_out TIMESTAMPTZ,
    requested_status attendance_status_enum,
    reason TEXT NOT NULL,
    status approval_status_enum NOT NULL DEFAULT 'PENDING',
    approved_by UUID,
    approved_at TIMESTAMPTZ,
    rejection_reason TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_att_corr_emp FOREIGN KEY (company_id, employee_id) REFERENCES employees(company_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_att_corr_rec FOREIGN KEY (company_id, attendance_record_id) REFERENCES attendance_records(company_id, id)
);

-- C. FACE RECOGNITION ATTENDANCE
CREATE TABLE face_recognition_cameras (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    camera_code VARCHAR(60) NOT NULL,
    camera_name VARCHAR(150) NOT NULL,
    location_label VARCHAR(150),
    camera_type VARCHAR(40) NOT NULL DEFAULT 'ENTRY_KIOSK',
    device_secret_encrypted TEXT,
    status device_status_enum NOT NULL DEFAULT 'ONLINE',
    last_heartbeat_at TIMESTAMPTZ,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_hrms_face_cam_company_id UNIQUE (company_id, id),
    CONSTRAINT fk_face_cam_branch FOREIGN KEY (company_id, branch_id) REFERENCES branches(company_id, id)
);

CREATE TABLE employee_face_profiles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    employee_id UUID NOT NULL,
    embedding_encrypted TEXT NOT NULL,
    embedding_version VARCHAR(30) NOT NULL DEFAULT 'v1',
    template_hash VARCHAR(64) NOT NULL,
    quality_score NUMERIC(5,4),
    liveness_verified BOOLEAN NOT NULL DEFAULT FALSE,
    consent_given BOOLEAN NOT NULL DEFAULT FALSE,
    consent_timestamp TIMESTAMPTZ,
    consent_withdrawn_at TIMESTAMPTZ,
    revoked_by UUID,
    revocation_reason TEXT,
    enrolled_by UUID,
    enrolled_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_face_prof_emp FOREIGN KEY (company_id, employee_id) REFERENCES employees(company_id, id) ON DELETE CASCADE
);

CREATE TABLE face_verification_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    camera_id UUID,
    branch_id UUID,
    employee_id UUID,
    punch_id UUID,
    attempted_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    liveness_passed BOOLEAN NOT NULL DEFAULT FALSE,
    confidence_score NUMERIC(6,4),
    verification_status face_verification_status_enum NOT NULL,
    failure_reason TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_face_log_cam FOREIGN KEY (company_id, camera_id) REFERENCES face_recognition_cameras(company_id, id),
    CONSTRAINT fk_face_log_br FOREIGN KEY (company_id, branch_id) REFERENCES branches(company_id, id),
    CONSTRAINT fk_face_log_emp FOREIGN KEY (company_id, employee_id) REFERENCES employees(company_id, id),
    CONSTRAINT fk_face_log_punch FOREIGN KEY (company_id, punch_id) REFERENCES attendance_punches(company_id, id)
);

-- D. FINGERPRINT BIOMETRIC ATTENDANCE
CREATE TABLE biometric_devices (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    branch_id UUID,
    device_code VARCHAR(60) NOT NULL,
    device_name VARCHAR(150) NOT NULL,
    manufacturer VARCHAR(80),
    model VARCHAR(80),
    serial_number VARCHAR(100),
    connection_mode biometric_connection_mode_enum NOT NULL DEFAULT 'PUSH_WEBHOOK',
    ip_address VARCHAR(64),
    port INTEGER,
    api_endpoint TEXT,
    api_key_encrypted TEXT,
    status device_status_enum NOT NULL DEFAULT 'OFFLINE',
    last_sync_at TIMESTAMPTZ,
    last_error_message TEXT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_hrms_bio_device_company_id UNIQUE (company_id, id),
    CONSTRAINT fk_bio_dev_branch FOREIGN KEY (company_id, branch_id) REFERENCES branches(company_id, id)
);

CREATE TABLE employee_biometric_mappings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    employee_id UUID NOT NULL,
    device_id UUID,
    biometric_user_id VARCHAR(80) NOT NULL,
    card_number VARCHAR(80),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_bio_map_emp FOREIGN KEY (company_id, employee_id) REFERENCES employees(company_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_bio_map_dev FOREIGN KEY (company_id, device_id) REFERENCES biometric_devices(company_id, id) ON DELETE CASCADE
);

CREATE TABLE biometric_sync_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    device_id UUID NOT NULL,
    sync_mode VARCHAR(30) NOT NULL,
    started_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMPTZ,
    records_received INTEGER NOT NULL DEFAULT 0,
    records_processed INTEGER NOT NULL DEFAULT 0,
    duplicates_ignored INTEGER NOT NULL DEFAULT 0,
    records_failed INTEGER NOT NULL DEFAULT 0,
    status VARCHAR(30) NOT NULL DEFAULT 'SUCCESS',
    error_summary TEXT,
    CONSTRAINT uq_hrms_bio_sync_company_id UNIQUE (company_id, id),
    CONSTRAINT fk_bio_sync_dev FOREIGN KEY (company_id, device_id) REFERENCES biometric_devices(company_id, id) ON DELETE CASCADE
);

CREATE TABLE biometric_device_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    device_id UUID NOT NULL,
    sync_history_id UUID,
    employee_id UUID,
    punch_id UUID,
    biometric_user_id VARCHAR(80) NOT NULL,
    punch_time TIMESTAMPTZ NOT NULL,
    punch_type punch_type_enum NOT NULL DEFAULT 'AUTO',
    offline_batch_id VARCHAR(80),
    idempotency_key VARCHAR(128) NOT NULL,
    processing_status VARCHAR(30) NOT NULL DEFAULT 'PROCESSED',
    raw_payload JSONB,
    error_message TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_hrms_bio_log_idempotency UNIQUE (company_id, idempotency_key),
    CONSTRAINT fk_bio_log_dev FOREIGN KEY (company_id, device_id) REFERENCES biometric_devices(company_id, id),
    CONSTRAINT fk_bio_log_sync FOREIGN KEY (company_id, sync_history_id) REFERENCES biometric_sync_history(company_id, id),
    CONSTRAINT fk_bio_log_emp FOREIGN KEY (company_id, employee_id) REFERENCES employees(company_id, id),
    CONSTRAINT fk_bio_log_punch FOREIGN KEY (company_id, punch_id) REFERENCES attendance_punches(company_id, id)
);

-- E. LEAVE & HOLIDAY MANAGEMENT
CREATE TABLE leave_policies (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    code VARCHAR(30) NOT NULL,
    name VARCHAR(120) NOT NULL,
    accrual_frequency VARCHAR(30) NOT NULL DEFAULT 'ANNUAL',
    allow_negative_balance BOOLEAN NOT NULL DEFAULT FALSE,
    sandwich_rule_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_hrms_leave_policy_company_id UNIQUE (company_id, id)
);

CREATE TABLE leave_types (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    leave_policy_id UUID,
    code VARCHAR(30) NOT NULL,
    name VARCHAR(100) NOT NULL,
    annual_quota NUMERIC(5,2) NOT NULL DEFAULT 12.00,
    carry_forward_limit NUMERIC(5,2) NOT NULL DEFAULT 0.00,
    encashment_allowed BOOLEAN NOT NULL DEFAULT FALSE,
    is_paid BOOLEAN NOT NULL DEFAULT TRUE,
    requires_approval BOOLEAN NOT NULL DEFAULT TRUE,
    max_consecutive_days INTEGER DEFAULT 30,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_hrms_leave_type_company_id UNIQUE (company_id, id),
    CONSTRAINT fk_leave_type_pol FOREIGN KEY (company_id, leave_policy_id) REFERENCES leave_policies(company_id, id)
);

CREATE TABLE leave_balances (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    employee_id UUID NOT NULL,
    leave_type_id UUID NOT NULL,
    year INTEGER NOT NULL,
    allocated_days NUMERIC(6,2) NOT NULL DEFAULT 0.00,
    accrued_days NUMERIC(6,2) NOT NULL DEFAULT 0.00,
    used_days NUMERIC(6,2) NOT NULL DEFAULT 0.00,
    pending_days NUMERIC(6,2) NOT NULL DEFAULT 0.00,
    carried_forward_days NUMERIC(6,2) NOT NULL DEFAULT 0.00,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_hrms_leave_bal_company_id UNIQUE (company_id, id),
    CONSTRAINT uq_hrms_leave_balance UNIQUE (company_id, employee_id, leave_type_id, year),
    CONSTRAINT fk_leave_bal_emp FOREIGN KEY (company_id, employee_id) REFERENCES employees(company_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_leave_bal_type FOREIGN KEY (company_id, leave_type_id) REFERENCES leave_types(company_id, id)
);

CREATE TABLE leave_applications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    employee_id UUID NOT NULL,
    leave_type_id UUID NOT NULL,
    workflow_transaction_id UUID,
    workflow_status VARCHAR(40),
    workflow_last_synced_at TIMESTAMPTZ,
    from_date DATE NOT NULL,
    to_date DATE NOT NULL,
    total_days NUMERIC(5,2) NOT NULL,
    is_half_day BOOLEAN NOT NULL DEFAULT FALSE,
    half_day_session VARCHAR(20),
    reason TEXT NOT NULL,
    status approval_status_enum NOT NULL DEFAULT 'PENDING',
    approved_by UUID,
    approved_at TIMESTAMPTZ,
    rejection_reason TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_hrms_leave_app_company_id UNIQUE (company_id, id),
    CONSTRAINT fk_leave_app_emp FOREIGN KEY (company_id, employee_id) REFERENCES employees(company_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_leave_app_type FOREIGN KEY (company_id, leave_type_id) REFERENCES leave_types(company_id, id)
);

CREATE TABLE leave_ledger_entries (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    leave_balance_id UUID NOT NULL,
    leave_application_id UUID,
    tx_type leave_ledger_tx_type_enum NOT NULL,
    tx_date DATE NOT NULL,
    days_delta NUMERIC(6,2) NOT NULL,
    balance_after NUMERIC(6,2) NOT NULL,
    reason VARCHAR(200) NOT NULL,
    idempotency_key VARCHAR(128) NOT NULL,
    created_by UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_hrms_leave_ledger_idemp UNIQUE (company_id, idempotency_key),
    CONSTRAINT fk_leave_led_bal FOREIGN KEY (company_id, leave_balance_id) REFERENCES leave_balances(company_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_leave_led_app FOREIGN KEY (company_id, leave_application_id) REFERENCES leave_applications(company_id, id)
);

CREATE TABLE holidays (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    branch_id UUID,
    holiday_date DATE NOT NULL,
    name VARCHAR(150) NOT NULL,
    holiday_type holiday_type_enum NOT NULL DEFAULT 'COMPANY',
    description TEXT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_holiday_branch FOREIGN KEY (company_id, branch_id) REFERENCES branches(company_id, id)
);

-- F. PAYROLL, ACCOUNTING & INDIA STATUTORY ENGINE
CREATE TABLE statutory_rule_configs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    rule_type statutory_rule_type_enum NOT NULL,
    state_code VARCHAR(10),
    effective_from DATE NOT NULL,
    effective_to DATE,
    rule_config_json JSONB NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE salary_components (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    code VARCHAR(40) NOT NULL,
    name VARCHAR(120) NOT NULL,
    component_type salary_component_type_enum NOT NULL,
    is_taxable BOOLEAN NOT NULL DEFAULT TRUE,
    is_pro_rata BOOLEAN NOT NULL DEFAULT TRUE,
    account_gl_code_id UUID,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_hrms_sal_comp_company_id UNIQUE (company_id, id)
);
COMMENT ON COLUMN salary_components.account_gl_code_id IS 'External ref -> account-main (chart_of_account.id)';

CREATE TABLE salary_structures (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    code VARCHAR(40) NOT NULL,
    name VARCHAR(150) NOT NULL,
    description TEXT,
    overtime_multiplier NUMERIC(5,2) NOT NULL DEFAULT 2.00,
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_hrms_sal_struct_company_id UNIQUE (company_id, id)
);

CREATE TABLE salary_structure_components (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    salary_structure_id UUID NOT NULL,
    salary_component_id UUID NOT NULL,
    calculation_mode VARCHAR(30) NOT NULL DEFAULT 'PCT_OF_CTC',
    percentage NUMERIC(6,2) NOT NULL DEFAULT 0.00,
    fixed_amount NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    sort_order INTEGER NOT NULL DEFAULT 1,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_hrms_struct_comp UNIQUE (company_id, salary_structure_id, salary_component_id),
    CONSTRAINT fk_struct_comp_struct FOREIGN KEY (company_id, salary_structure_id) REFERENCES salary_structures(company_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_struct_comp_comp FOREIGN KEY (company_id, salary_component_id) REFERENCES salary_components(company_id, id)
);

CREATE TABLE employee_salaries (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    employee_id UUID NOT NULL,
    salary_structure_id UUID,
    effective_from DATE NOT NULL,
    effective_to DATE,
    ctc_monthly NUMERIC(14,2) NOT NULL,
    pf_applicable BOOLEAN NOT NULL DEFAULT TRUE,
    esi_applicable BOOLEAN NOT NULL DEFAULT TRUE,
    pt_applicable BOOLEAN NOT NULL DEFAULT TRUE,
    lwf_applicable BOOLEAN NOT NULL DEFAULT TRUE,
    tds_regime VARCHAR(20) NOT NULL DEFAULT 'NEW',
    tds_monthly_override NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    is_current BOOLEAN NOT NULL DEFAULT TRUE,
    revision_reason TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_hrms_emp_salary_company_id UNIQUE (company_id, id),
    CONSTRAINT fk_emp_sal_emp FOREIGN KEY (company_id, employee_id) REFERENCES employees(company_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_emp_sal_struct FOREIGN KEY (company_id, salary_structure_id) REFERENCES salary_structures(company_id, id)
);

CREATE TABLE employee_salary_components (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    employee_salary_id UUID NOT NULL,
    salary_component_id UUID NOT NULL,
    monthly_amount NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_hrms_emp_sal_comp UNIQUE (company_id, employee_salary_id, salary_component_id),
    CONSTRAINT fk_emp_sal_comp_sal FOREIGN KEY (company_id, employee_salary_id) REFERENCES employee_salaries(company_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_emp_sal_comp_comp FOREIGN KEY (company_id, salary_component_id) REFERENCES salary_components(company_id, id)
);

CREATE TABLE overtime_records (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    employee_id UUID NOT NULL,
    overtime_date DATE NOT NULL,
    hours NUMERIC(6,2) NOT NULL,
    rate_multiplier NUMERIC(5,2) NOT NULL DEFAULT 2.00,
    amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    status approval_status_enum NOT NULL DEFAULT 'PENDING',
    approved_by UUID,
    remarks TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_ot_emp FOREIGN KEY (company_id, employee_id) REFERENCES employees(company_id, id) ON DELETE CASCADE
);

CREATE TABLE salary_advances (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    employee_id UUID NOT NULL,
    workflow_transaction_id UUID,
    workflow_status VARCHAR(40),
    request_date DATE NOT NULL,
    amount NUMERIC(14,2) NOT NULL,
    recovered_amount NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    deduction_month INTEGER,
    deduction_year INTEGER,
    reason TEXT,
    status approval_status_enum NOT NULL DEFAULT 'PENDING',
    approved_by UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_adv_emp FOREIGN KEY (company_id, employee_id) REFERENCES employees(company_id, id) ON DELETE CASCADE
);

CREATE TABLE employee_loans (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    employee_id UUID NOT NULL,
    loan_code VARCHAR(40) NOT NULL,
    principal_amount NUMERIC(14,2) NOT NULL,
    interest_rate NUMERIC(5,2) NOT NULL DEFAULT 0.00,
    tenure_months INTEGER NOT NULL DEFAULT 12,
    emi_amount NUMERIC(14,2) NOT NULL,
    outstanding_amount NUMERIC(14,2) NOT NULL,
    start_month INTEGER NOT NULL,
    start_year INTEGER NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_hrms_loan_company_id UNIQUE (company_id, id),
    CONSTRAINT fk_loan_emp FOREIGN KEY (company_id, employee_id) REFERENCES employees(company_id, id) ON DELETE CASCADE
);

CREATE TABLE payroll_runs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    payroll_month INTEGER NOT NULL,
    payroll_year INTEGER NOT NULL,
    run_type payroll_run_type_enum NOT NULL DEFAULT 'REGULAR',
    run_number INTEGER NOT NULL DEFAULT 1,
    calculation_version INTEGER NOT NULL DEFAULT 1,
    period_start DATE NOT NULL,
    period_end DATE NOT NULL,
    total_employees INTEGER NOT NULL DEFAULT 0,
    total_gross NUMERIC(16,2) NOT NULL DEFAULT 0.00,
    total_employer_contributions NUMERIC(16,2) NOT NULL DEFAULT 0.00,
    total_deductions NUMERIC(16,2) NOT NULL DEFAULT 0.00,
    total_net NUMERIC(16,2) NOT NULL DEFAULT 0.00,
    status payroll_run_status_enum NOT NULL DEFAULT 'DRAFT',
    workflow_transaction_id UUID,
    workflow_status VARCHAR(40),
    workflow_last_synced_at TIMESTAMPTZ,
    accounting_status integration_sync_status_enum NOT NULL DEFAULT 'NOT_STARTED',
    correlation_id VARCHAR(64),
    processed_by UUID,
    processed_at TIMESTAMPTZ,
    approved_by UUID,
    approved_at TIMESTAMPTZ,
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_hrms_payroll_run_company_id UNIQUE (company_id, id),
    CONSTRAINT uq_hrms_payroll_period_run UNIQUE (company_id, payroll_year, payroll_month, run_type, run_number)
);

CREATE TABLE fnf_settlements (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    employee_id UUID NOT NULL,
    payroll_run_id UUID,
    exit_date DATE NOT NULL,
    leave_encashment_days NUMERIC(6,2) NOT NULL DEFAULT 0.00,
    leave_encashment_amount NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    gratuity_amount NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    notice_recovery_amount NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    loan_recovery_amount NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    net_settlement_amount NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    status approval_status_enum NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_hrms_fnf_company_id UNIQUE (company_id, id),
    CONSTRAINT fk_fnf_emp FOREIGN KEY (company_id, employee_id) REFERENCES employees(company_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_fnf_run FOREIGN KEY (company_id, payroll_run_id) REFERENCES payroll_runs(company_id, id)
);

CREATE TABLE payroll_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    payroll_run_id UUID NOT NULL,
    employee_id UUID NOT NULL,
    salary_revision_id UUID,
    fnf_settlement_id UUID,
    calculation_version INTEGER NOT NULL DEFAULT 1,
    working_days NUMERIC(6,2) NOT NULL DEFAULT 30.00,
    present_days NUMERIC(6,2) NOT NULL DEFAULT 0.00,
    absent_days NUMERIC(6,2) NOT NULL DEFAULT 0.00,
    paid_leave_days NUMERIC(6,2) NOT NULL DEFAULT 0.00,
    lwp_days NUMERIC(6,2) NOT NULL DEFAULT 0.00,
    overtime_hours NUMERIC(6,2) NOT NULL DEFAULT 0.00,
    arrears_pay NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    gross_earnings NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    pf_deduction NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    employer_pf_contribution NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    esi_deduction NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    employer_esi_contribution NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    pt_deduction NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    tds_deduction NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    lwf_employee_deduction NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    lwf_employer_contribution NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    gratuity_accrual NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    lwp_deduction NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    advance_deduction NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    loan_deduction NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    other_deductions NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    total_deductions NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    net_pay NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    calculation_inputs_json JSONB,
    salary_snapshot_json JSONB,
    statutory_snapshot_json JSONB,
    salary_snapshot_hash VARCHAR(64),
    statutory_snapshot_hash VARCHAR(64),
    calculated_at TIMESTAMPTZ,
    finalized_at TIMESTAMPTZ,
    is_on_hold BOOLEAN NOT NULL DEFAULT FALSE,
    hold_reason TEXT,
    payment_status payment_status_enum NOT NULL DEFAULT 'PENDING',
    bank_reference VARCHAR(120),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_hrms_payroll_item_company_id UNIQUE (company_id, id),
    CONSTRAINT uq_hrms_payroll_item_company_emp UNIQUE (company_id, id, employee_id),
    CONSTRAINT uq_hrms_payroll_item_emp UNIQUE (company_id, payroll_run_id, employee_id),
    CONSTRAINT fk_pi_run FOREIGN KEY (company_id, payroll_run_id) REFERENCES payroll_runs(company_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_pi_emp FOREIGN KEY (company_id, employee_id) REFERENCES employees(company_id, id),
    CONSTRAINT fk_pi_sal FOREIGN KEY (company_id, salary_revision_id) REFERENCES employee_salaries(company_id, id),
    CONSTRAINT fk_pi_fnf FOREIGN KEY (company_id, fnf_settlement_id) REFERENCES fnf_settlements(company_id, id)
);

CREATE TABLE loan_repayments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    loan_id UUID NOT NULL,
    payroll_item_id UUID,
    repayment_date DATE NOT NULL,
    amount NUMERIC(14,2) NOT NULL,
    balance_after NUMERIC(14,2) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_lr_loan FOREIGN KEY (company_id, loan_id) REFERENCES employee_loans(company_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_lr_pi FOREIGN KEY (company_id, payroll_item_id) REFERENCES payroll_items(company_id, id)
);

CREATE TABLE payroll_arrears (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    employee_id UUID NOT NULL,
    employee_salary_id UUID NOT NULL,
    payroll_item_id UUID,
    arrear_month INTEGER NOT NULL,
    arrear_year INTEGER NOT NULL,
    amount NUMERIC(14,2) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_pa_emp FOREIGN KEY (company_id, employee_id) REFERENCES employees(company_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_pa_sal FOREIGN KEY (company_id, employee_salary_id) REFERENCES employee_salaries(company_id, id),
    CONSTRAINT fk_pa_pi FOREIGN KEY (company_id, payroll_item_id) REFERENCES payroll_items(company_id, id)
);

CREATE TABLE payroll_item_components (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    payroll_item_id UUID NOT NULL,
    salary_component_id UUID,
    component_code VARCHAR(40) NOT NULL,
    component_name VARCHAR(120) NOT NULL,
    component_type salary_component_type_enum NOT NULL,
    amount NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_hrms_payroll_item_comp_code UNIQUE (company_id, payroll_item_id, component_code),
    CONSTRAINT fk_pic_pi FOREIGN KEY (company_id, payroll_item_id) REFERENCES payroll_items(company_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_pic_comp FOREIGN KEY (company_id, salary_component_id) REFERENCES salary_components(company_id, id)
);

CREATE TABLE payroll_accounting_postings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    payroll_run_id UUID NOT NULL,
    posting_type posting_type_enum NOT NULL DEFAULT 'ORIGINAL',
    reversal_of_posting_id UUID,
    idempotency_key VARCHAR(128) NOT NULL,
    correlation_id VARCHAR(64),
    request_payload_hash VARCHAR(64),
    currency_code VARCHAR(10) NOT NULL DEFAULT 'INR',
    external_journal_entry_id UUID,
    external_reversal_journal_entry_id UUID,
    response_reference VARCHAR(120),
    total_debit NUMERIC(16,2) NOT NULL,
    total_credit NUMERIC(16,2) NOT NULL,
    status integration_sync_status_enum NOT NULL DEFAULT 'PENDING',
    attempt_count INTEGER NOT NULL DEFAULT 0,
    last_attempt_at TIMESTAMPTZ,
    last_error_message TEXT,
    posted_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_hrms_acct_post_company_id UNIQUE (company_id, id),
    CONSTRAINT uq_hrms_acct_post_idempotency UNIQUE (company_id, idempotency_key),
    CONSTRAINT fk_ap_run FOREIGN KEY (company_id, payroll_run_id) REFERENCES payroll_runs(company_id, id),
    CONSTRAINT fk_ap_rev FOREIGN KEY (company_id, reversal_of_posting_id) REFERENCES payroll_accounting_postings(company_id, id)
);
COMMENT ON COLUMN payroll_accounting_postings.external_journal_entry_id IS 'External ref -> account-main (gl_journal_entry.id)';

CREATE TABLE payslips (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    payroll_item_id UUID NOT NULL,
    employee_id UUID NOT NULL,
    payslip_number VARCHAR(60) NOT NULL,
    payroll_month INTEGER NOT NULL,
    payroll_year INTEGER NOT NULL,
    pdf_storage_key VARCHAR(255),
    communication_notification_id UUID,
    generated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    emailed_at TIMESTAMPTZ,
    CONSTRAINT uq_hrms_payslip_item UNIQUE (company_id, payroll_item_id),
    CONSTRAINT uq_hrms_payslip_number UNIQUE (company_id, payslip_number),
    CONSTRAINT fk_ps_pi_emp FOREIGN KEY (company_id, payroll_item_id, employee_id) REFERENCES payroll_items(company_id, id, employee_id),
    CONSTRAINT fk_ps_emp FOREIGN KEY (company_id, employee_id) REFERENCES employees(company_id, id)
);

-- G. ESS, SETTINGS, AUDIT & INTEGRATION RELIABILITY
CREATE TABLE hr_company_settings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL UNIQUE,
    employee_id_prefix VARCHAR(20) NOT NULL DEFAULT 'EMP',
    employee_id_seq INTEGER NOT NULL DEFAULT 1,
    default_shift_id UUID,
    working_days_per_month INTEGER NOT NULL DEFAULT 30,
    payroll_cutoff_day INTEGER NOT NULL DEFAULT 25,
    face_recognition_threshold NUMERIC(5,4) NOT NULL DEFAULT 0.6200,
    liveness_required BOOLEAN NOT NULL DEFAULT TRUE,
    duplicate_punch_window_minutes INTEGER NOT NULL DEFAULT 5,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cs_shift FOREIGN KEY (company_id, default_shift_id) REFERENCES shifts(company_id, id)
);

CREATE TABLE hr_announcements (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    branch_id UUID,
    department_id UUID,
    title VARCHAR(200) NOT NULL,
    content TEXT NOT NULL,
    priority VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    published_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_ann_branch FOREIGN KEY (company_id, branch_id) REFERENCES branches(company_id, id),
    CONSTRAINT fk_ann_dept FOREIGN KEY (company_id, department_id) REFERENCES departments(company_id, id)
);

CREATE TABLE hr_requests (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    employee_id UUID NOT NULL,
    workflow_transaction_id UUID,
    workflow_status VARCHAR(40),
    request_type VARCHAR(50) NOT NULL,
    subject VARCHAR(200) NOT NULL,
    description TEXT NOT NULL,
    status approval_status_enum NOT NULL DEFAULT 'PENDING',
    resolved_by UUID,
    resolved_at TIMESTAMPTZ,
    resolution_notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_req_emp FOREIGN KEY (company_id, employee_id) REFERENCES employees(company_id, id) ON DELETE CASCADE
);

CREATE TABLE workforce_allocations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    employee_id UUID NOT NULL,
    branch_id UUID,
    shift_id UUID,
    work_center_id UUID,
    manufacturing_operation_id UUID,
    manufacturing_order_id UUID,
    effective_from DATE NOT NULL,
    effective_to DATE,
    sync_status integration_sync_status_enum NOT NULL DEFAULT 'SYNCED',
    last_synced_at TIMESTAMPTZ,
    last_error_message TEXT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_wa_emp FOREIGN KEY (company_id, employee_id) REFERENCES employees(company_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_wa_branch FOREIGN KEY (company_id, branch_id) REFERENCES branches(company_id, id),
    CONSTRAINT fk_wa_shift FOREIGN KEY (company_id, shift_id) REFERENCES shifts(company_id, id)
);
COMMENT ON COLUMN workforce_allocations.work_center_id IS 'External ref -> manufacturing (GAP: work_center table not yet in manufacturing)';

CREATE TABLE notification_dispatch_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    employee_id UUID,
    communication_request_id UUID,
    event_type VARCHAR(80) NOT NULL,
    channel VARCHAR(30) NOT NULL DEFAULT 'EMAIL',
    idempotency_key VARCHAR(128) NOT NULL,
    correlation_id VARCHAR(64),
    dispatch_status integration_sync_status_enum NOT NULL DEFAULT 'PENDING',
    retry_count INTEGER NOT NULL DEFAULT 0,
    last_error_message TEXT,
    dispatched_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_hrms_notif_idempotency UNIQUE (company_id, idempotency_key),
    CONSTRAINT fk_ndl_emp FOREIGN KEY (company_id, employee_id) REFERENCES employees(company_id, id)
);

CREATE TABLE hrms_outbox_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    aggregate_type VARCHAR(60) NOT NULL,
    aggregate_id UUID NOT NULL,
    event_type VARCHAR(80) NOT NULL,
    event_version INTEGER NOT NULL DEFAULT 1,
    partition_key VARCHAR(128),
    idempotency_key VARCHAR(128) NOT NULL,
    correlation_id VARCHAR(64),
    payload JSONB NOT NULL,
    status outbox_status_enum NOT NULL DEFAULT 'PENDING',
    retry_count INTEGER NOT NULL DEFAULT 0,
    next_retry_at TIMESTAMPTZ,
    error_message TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMPTZ,
    CONSTRAINT uq_hrms_outbox_idempotency UNIQUE (company_id, idempotency_key)
);

CREATE TABLE hrms_inbox_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    source_service VARCHAR(60) NOT NULL,
    event_type VARCHAR(80) NOT NULL,
    idempotency_key VARCHAR(128) NOT NULL,
    correlation_id VARCHAR(64),
    payload JSONB NOT NULL,
    processing_status outbox_status_enum NOT NULL DEFAULT 'PENDING',
    retry_count INTEGER NOT NULL DEFAULT 0,
    next_retry_at TIMESTAMPTZ,
    error_message TEXT,
    received_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMPTZ,
    CONSTRAINT uq_hrms_inbox_idempotency UNIQUE (company_id, source_service, idempotency_key)
);

CREATE TABLE hrms_audit_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL,
    actor_user_id UUID,
    module_name VARCHAR(60) NOT NULL,
    entity_name VARCHAR(80) NOT NULL,
    entity_id UUID NOT NULL,
    action_type VARCHAR(40) NOT NULL,
    old_value JSONB,
    new_value JSONB,
    ip_address VARCHAR(64),
    performed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
-- ==============================================================================
-- V3: HRMS CHECK Constraints & PostgreSQL 16 btree_gist Exclusion Constraints
-- ==============================================================================

-- Employees: date chronology
ALTER TABLE employees
    ADD CONSTRAINT chk_emp_confirmation_date CHECK (confirmation_date IS NULL OR confirmation_date >= joining_date),
    ADD CONSTRAINT chk_emp_last_working_date CHECK (last_working_date IS NULL OR last_working_date >= joining_date),
    ADD CONSTRAINT chk_emp_resignation_date CHECK (resignation_date IS NULL OR resignation_date >= joining_date),
    ADD CONSTRAINT chk_emp_termination_date CHECK (termination_date IS NULL OR termination_date >= joining_date);

-- Shifts & Employee Shifts
ALTER TABLE shifts
    ADD CONSTRAINT chk_shift_grace_nonneg CHECK (grace_minutes >= 0),
    ADD CONSTRAINT chk_shift_break_nonneg CHECK (break_minutes >= 0),
    ADD CONSTRAINT chk_shift_half_day_pos CHECK (half_day_hours > 0),
    ADD CONSTRAINT chk_shift_full_day_ge_half CHECK (full_day_hours >= half_day_hours);

ALTER TABLE employee_shifts
    ADD CONSTRAINT chk_emp_shift_dates CHECK (effective_to IS NULL OR effective_to >= effective_from),
    ADD CONSTRAINT exc_emp_shift_primary_overlap EXCLUDE USING gist (
        company_id WITH =,
        employee_id WITH =,
        daterange(effective_from, COALESCE(effective_to, 'infinity'::date), '[]') WITH &&
    ) WHERE (is_primary = TRUE AND is_deleted = FALSE);

-- Attendance Records
ALTER TABLE attendance_records
    ADD CONSTRAINT chk_att_shift_window CHECK (shift_end_at IS NULL OR shift_start_at IS NULL OR shift_end_at > shift_start_at),
    ADD CONSTRAINT chk_att_working_hours CHECK (working_hours >= 0),
    ADD CONSTRAINT chk_att_overtime_hours CHECK (overtime_hours >= 0),
    ADD CONSTRAINT chk_att_late_mins CHECK (late_minutes >= 0),
    ADD CONSTRAINT chk_att_early_mins CHECK (early_departure_minutes >= 0),
    ADD CONSTRAINT chk_att_punch_count CHECK (total_punch_count >= 0);

-- Leave Applications & Balances
ALTER TABLE leave_applications
    ADD CONSTRAINT chk_leave_dates CHECK (to_date >= from_date),
    ADD CONSTRAINT chk_leave_total_days CHECK (total_days > 0),
    ADD CONSTRAINT exc_leave_approved_overlap EXCLUDE USING gist (
        company_id WITH =,
        employee_id WITH =,
        daterange(from_date, to_date, '[]') WITH &&
    ) WHERE (status = 'APPROVED' AND is_deleted = FALSE AND is_half_day = FALSE);

ALTER TABLE leave_balances
    ADD CONSTRAINT chk_leave_bal_used_nonneg CHECK (used_days >= 0),
    ADD CONSTRAINT chk_leave_bal_pending_nonneg CHECK (pending_days >= 0);

CREATE OR REPLACE FUNCTION hr_statutory_rule_key(rt statutory_rule_type_enum, sc VARCHAR)
RETURNS TEXT AS $$
    SELECT rt::text || ':' || COALESCE(sc, '');
$$ LANGUAGE SQL IMMUTABLE;

-- Statutory Rules & Employee Salaries
ALTER TABLE statutory_rule_configs
    ADD CONSTRAINT chk_stat_dates CHECK (effective_to IS NULL OR effective_to >= effective_from),
    ADD CONSTRAINT exc_stat_rule_overlap EXCLUDE USING gist (
        company_id WITH =,
        hr_statutory_rule_key(rule_type, state_code) WITH =,
        daterange(effective_from, COALESCE(effective_to, 'infinity'::date), '[]') WITH &&
    ) WHERE (is_active = TRUE AND is_deleted = FALSE);

ALTER TABLE employee_salaries
    ADD CONSTRAINT chk_emp_sal_dates CHECK (effective_to IS NULL OR effective_to >= effective_from),
    ADD CONSTRAINT chk_emp_sal_ctc CHECK (ctc_monthly >= 0),
    ADD CONSTRAINT chk_emp_sal_tds CHECK (tds_monthly_override >= 0),
    ADD CONSTRAINT exc_emp_sal_overlap EXCLUDE USING gist (
        company_id WITH =,
        employee_id WITH =,
        daterange(effective_from, COALESCE(effective_to, 'infinity'::date), '[]') WITH &&
    ) WHERE (is_deleted = FALSE);

ALTER TABLE employee_salary_components
    ADD CONSTRAINT chk_emp_sal_comp_amt CHECK (monthly_amount >= 0);

-- Overtime, Advances, Loans
ALTER TABLE overtime_records
    ADD CONSTRAINT chk_ot_hours CHECK (hours > 0),
    ADD CONSTRAINT chk_ot_mult CHECK (rate_multiplier > 0),
    ADD CONSTRAINT chk_ot_amt CHECK (amount >= 0);

ALTER TABLE salary_advances
    ADD CONSTRAINT chk_adv_amt CHECK (amount > 0),
    ADD CONSTRAINT chk_adv_rec CHECK (recovered_amount >= 0 AND recovered_amount <= amount);

ALTER TABLE employee_loans
    ADD CONSTRAINT chk_loan_principal CHECK (principal_amount > 0),
    ADD CONSTRAINT chk_loan_emi CHECK (emi_amount > 0),
    ADD CONSTRAINT chk_loan_tenure CHECK (tenure_months > 0),
    ADD CONSTRAINT chk_loan_outstanding CHECK (outstanding_amount >= 0),
    ADD CONSTRAINT chk_loan_interest CHECK (interest_rate >= 0);

ALTER TABLE loan_repayments
    ADD CONSTRAINT chk_lr_amt CHECK (amount > 0),
    ADD CONSTRAINT chk_lr_bal CHECK (balance_after >= 0);

-- Payroll Runs, Items & Accounting Postings
ALTER TABLE payroll_runs
    ADD CONSTRAINT chk_pr_month CHECK (payroll_month BETWEEN 1 AND 12),
    ADD CONSTRAINT chk_pr_year CHECK (payroll_year BETWEEN 2000 AND 2100),
    ADD CONSTRAINT chk_pr_period CHECK (period_end >= period_start),
    ADD CONSTRAINT chk_pr_totals CHECK (total_employees >= 0 AND total_gross >= 0 AND total_employer_contributions >= 0 AND total_deductions >= 0 AND total_net >= 0);

ALTER TABLE payroll_items
    ADD CONSTRAINT chk_pi_days CHECK (working_days > 0 AND present_days >= 0 AND absent_days >= 0 AND paid_leave_days >= 0 AND lwp_days >= 0 AND overtime_hours >= 0),
    ADD CONSTRAINT chk_pi_amounts CHECK (
        gross_earnings >= 0 AND pf_deduction >= 0 AND employer_pf_contribution >= 0
        AND esi_deduction >= 0 AND employer_esi_contribution >= 0 AND pt_deduction >= 0
        AND tds_deduction >= 0 AND lwf_employee_deduction >= 0 AND lwf_employer_contribution >= 0
        AND gratuity_accrual >= 0 AND lwp_deduction >= 0 AND advance_deduction >= 0
        AND loan_deduction >= 0 AND other_deductions >= 0 AND total_deductions >= 0 AND net_pay >= 0
    ),
    ADD CONSTRAINT chk_pi_net_arithmetic CHECK (net_pay = GREATEST(0, gross_earnings - total_deductions));

ALTER TABLE payroll_accounting_postings
    ADD CONSTRAINT chk_acct_post_balanced CHECK (total_debit = total_credit AND total_debit >= 0),
    ADD CONSTRAINT chk_acct_post_attempts CHECK (attempt_count >= 0);
-- ==============================================================================
-- V4: PostgreSQL 16 Partial Unique Indexes, NULLS NOT DISTINCT & Supporting Indexes
-- ==============================================================================

-- Partial Unique Indexes for Soft-Deletable Master Tables
CREATE UNIQUE INDEX uq_hrms_branch_company_code ON branches (company_id, code) WHERE is_deleted = FALSE;
CREATE UNIQUE INDEX uq_hrms_dept_company_code ON departments (company_id, code) WHERE is_deleted = FALSE;
CREATE UNIQUE INDEX uq_hrms_desig_company_code ON designations (company_id, code) WHERE is_deleted = FALSE;
CREATE UNIQUE INDEX uq_hrms_shift_company_code ON shifts (company_id, code) WHERE is_deleted = FALSE;

CREATE UNIQUE INDEX uq_hrms_emp_company_code ON employees (company_id, employee_code) WHERE is_deleted = FALSE;
CREATE UNIQUE INDEX uq_hrms_emp_company_email ON employees (company_id, LOWER(work_email)) WHERE is_deleted = FALSE;

CREATE UNIQUE INDEX uq_hrms_att_emp_date ON attendance_records (company_id, employee_id, attendance_date) WHERE is_deleted = FALSE;
CREATE UNIQUE INDEX uq_hrms_face_cam_code ON face_recognition_cameras (company_id, camera_code) WHERE is_deleted = FALSE;
CREATE UNIQUE INDEX uq_hrms_face_profile_active ON employee_face_profiles (company_id, employee_id) WHERE is_active = TRUE AND is_deleted = FALSE;

CREATE UNIQUE INDEX uq_hrms_bio_device_code ON biometric_devices (company_id, device_code) WHERE is_deleted = FALSE;
CREATE UNIQUE INDEX uq_hrms_bio_mapping ON employee_biometric_mappings (company_id, device_id, biometric_user_id) NULLS NOT DISTINCT WHERE is_deleted = FALSE;

CREATE UNIQUE INDEX uq_hrms_leave_policy_code ON leave_policies (company_id, code) WHERE is_deleted = FALSE;
CREATE UNIQUE INDEX uq_hrms_leave_type_code ON leave_types (company_id, code) WHERE is_deleted = FALSE;

CREATE UNIQUE INDEX uq_hrms_sal_comp_code ON salary_components (company_id, code) WHERE is_deleted = FALSE;
CREATE UNIQUE INDEX uq_hrms_sal_struct_code ON salary_structures (company_id, code) WHERE is_deleted = FALSE;
CREATE UNIQUE INDEX uq_hrms_emp_salary_current ON employee_salaries (company_id, employee_id) WHERE is_current = TRUE AND is_deleted = FALSE;
CREATE UNIQUE INDEX uq_hrms_loan_code ON employee_loans (company_id, loan_code) WHERE is_deleted = FALSE;

-- Single reversal per original accounting posting
CREATE UNIQUE INDEX uq_hrms_acct_single_reversal ON payroll_accounting_postings (company_id, reversal_of_posting_id)
    WHERE posting_type = 'REVERSAL' AND reversal_of_posting_id IS NOT NULL;

-- Supporting Operational & FIFO Polling Indexes
CREATE INDEX idx_hrms_branches_company ON branches (company_id, is_deleted);
CREATE INDEX idx_hrms_departments_company ON departments (company_id, is_deleted);
CREATE INDEX idx_hrms_designations_company ON designations (company_id, is_deleted);
CREATE INDEX idx_hrms_emp_auth_user ON employees (auth_user_id);
CREATE INDEX idx_hrms_emp_status ON employees (company_id, status, is_deleted);
CREATE INDEX idx_hrms_att_company_date_status ON attendance_records (company_id, attendance_date, status);
CREATE INDEX idx_hrms_punch_emp_time ON attendance_punches (company_id, employee_id, punch_time);
CREATE INDEX idx_hrms_face_logs_time ON face_verification_logs (company_id, attempted_at);
CREATE INDEX idx_hrms_bio_log_device_time ON biometric_device_logs (device_id, punch_time);
CREATE INDEX idx_hrms_leave_app_status ON leave_applications (company_id, status, is_deleted);
CREATE INDEX idx_hrms_holidays_date ON holidays (company_id, holiday_date);
CREATE INDEX idx_hrms_emp_salary_effective ON employee_salaries (company_id, employee_id, effective_from);
CREATE INDEX idx_hrms_payroll_items_emp ON payroll_items (company_id, employee_id);
CREATE INDEX idx_hrms_payslip_emp_period ON payslips (company_id, employee_id, payroll_year, payroll_month);
CREATE INDEX idx_hrms_acct_post_run ON payroll_accounting_postings (company_id, payroll_run_id);
CREATE INDEX idx_hrms_outbox_poll ON hrms_outbox_events (status, next_retry_at, created_at);
CREATE INDEX idx_hrms_inbox_retry ON hrms_inbox_events (processing_status, next_retry_at);
CREATE INDEX idx_hrms_audit_entity ON hrms_audit_logs (company_id, entity_name, entity_id);
CREATE INDEX idx_hrms_audit_time ON hrms_audit_logs (company_id, performed_at);
-- ==============================================================================
-- V5: PostgreSQL 16 Functions & Triggers
--   1. Auto-update updated_at on mutable tables
--   2. Enforce payroll snapshot presence on finalization & immutability afterward
--   3. Prevent deletion of finalized/approved/paid payroll runs & items
--   4. Block face verification if employee consent is withdrawn
-- ==============================================================================

CREATE OR REPLACE FUNCTION hr_set_updated_at()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- Apply updated_at trigger to mutable tables
DO $$
DECLARE
    tbl TEXT;
BEGIN
    FOREACH tbl IN ARRAY ARRAY[
        'branches', 'departments', 'designations', 'shifts', 'employees',
        'employee_profiles', 'employee_emergency_contacts', 'employee_documents',
        'employee_shifts', 'attendance_records', 'attendance_corrections',
        'face_recognition_cameras', 'employee_face_profiles', 'biometric_devices',
        'employee_biometric_mappings', 'leave_policies', 'leave_types', 'leave_balances',
        'leave_applications', 'holidays', 'statutory_rule_configs', 'salary_components',
        'salary_structures', 'salary_structure_components', 'employee_salaries',
        'employee_salary_components', 'overtime_records', 'salary_advances',
        'employee_loans', 'payroll_runs', 'fnf_settlements', 'payroll_items',
        'payroll_accounting_postings', 'hr_company_settings', 'hr_requests',
        'workforce_allocations'
    ]
    LOOP
        EXECUTE format('DROP TRIGGER IF EXISTS trg_%I_updated_at ON %I;', tbl, tbl);
        EXECUTE format('CREATE TRIGGER trg_%I_updated_at BEFORE UPDATE ON %I FOR EACH ROW EXECUTE FUNCTION hr_set_updated_at();', tbl, tbl);
    END LOOP;
END $$;

-- Protect finalized payroll_runs from mutation or deletion
CREATE OR REPLACE FUNCTION hr_protect_finalized_payroll_run()
RETURNS TRIGGER AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        IF OLD.status IN ('APPROVED', 'PAID') THEN
            RAISE EXCEPTION 'Cannot delete finalized payroll run (id=%, status=%)', OLD.id, OLD.status;
        END IF;
        RETURN OLD;
    END IF;

    IF OLD.status IN ('APPROVED', 'PAID') THEN
        IF NEW.is_deleted = TRUE AND OLD.is_deleted = FALSE THEN
            RAISE EXCEPTION 'Cannot soft-delete finalized payroll run (id=%)', OLD.id;
        END IF;
        IF NEW.total_gross IS DISTINCT FROM OLD.total_gross
           OR NEW.total_deductions IS DISTINCT FROM OLD.total_deductions
           OR NEW.total_net IS DISTINCT FROM OLD.total_net
           OR NEW.payroll_month IS DISTINCT FROM OLD.payroll_month
           OR NEW.payroll_year IS DISTINCT FROM OLD.payroll_year THEN
            RAISE EXCEPTION 'Cannot mutate monetary/period totals of finalized payroll run (id=%)', OLD.id;
        END IF;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_payroll_run_protect
    BEFORE UPDATE OR DELETE ON payroll_runs
    FOR EACH ROW EXECUTE FUNCTION hr_protect_finalized_payroll_run();

-- Enforce snapshots at finalization & protect finalized payroll_items
CREATE OR REPLACE FUNCTION hr_protect_finalized_payroll_item()
RETURNS TRIGGER AS $$
DECLARE
    run_status payroll_run_status_enum;
BEGIN
    SELECT status INTO run_status FROM payroll_runs WHERE id = COALESCE(NEW.payroll_run_id, OLD.payroll_run_id);

    IF TG_OP = 'DELETE' THEN
        IF OLD.finalized_at IS NOT NULL OR run_status IN ('APPROVED', 'PAID') THEN
            RAISE EXCEPTION 'Cannot delete finalized payroll item (id=%)', OLD.id;
        END IF;
        RETURN OLD;
    END IF;

    IF NEW.finalized_at IS NOT NULL THEN
        IF NEW.salary_snapshot_json IS NULL OR NEW.statutory_snapshot_json IS NULL
           OR NEW.salary_snapshot_hash IS NULL OR NEW.statutory_snapshot_hash IS NULL THEN
            RAISE EXCEPTION 'Finalizing payroll item (id=%) requires salary & statutory snapshots and hashes', NEW.id;
        END IF;
    END IF;

    IF OLD.finalized_at IS NOT NULL OR run_status IN ('APPROVED', 'PAID') THEN
        IF NEW.is_deleted = TRUE AND OLD.is_deleted = FALSE THEN
            RAISE EXCEPTION 'Cannot soft-delete finalized payroll item (id=%)', OLD.id;
        END IF;
        IF NEW.salary_snapshot_json IS DISTINCT FROM OLD.salary_snapshot_json
           OR NEW.statutory_snapshot_json IS DISTINCT FROM OLD.statutory_snapshot_json
           OR NEW.salary_snapshot_hash IS DISTINCT FROM OLD.salary_snapshot_hash
           OR NEW.statutory_snapshot_hash IS DISTINCT FROM OLD.statutory_snapshot_hash
           OR NEW.gross_earnings IS DISTINCT FROM OLD.gross_earnings
           OR NEW.total_deductions IS DISTINCT FROM OLD.total_deductions
           OR NEW.net_pay IS DISTINCT FROM OLD.net_pay THEN
            RAISE EXCEPTION 'Cannot mutate snapshots or monetary amounts on finalized payroll item (id=%)', OLD.id;
        END IF;
    END IF;

    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_payroll_item_protect
    BEFORE INSERT OR UPDATE OR DELETE ON payroll_items
    FOR EACH ROW EXECUTE FUNCTION hr_protect_finalized_payroll_item();

-- Block MATCHED face verification logs when employee consent is withdrawn or inactive
CREATE OR REPLACE FUNCTION hr_block_withdrawn_face_verification()
RETURNS TRIGGER AS $$
DECLARE
    has_valid_consent BOOLEAN;
BEGIN
    IF NEW.verification_status = 'MATCHED' AND NEW.employee_id IS NOT NULL THEN
        SELECT EXISTS (
            SELECT 1 FROM employee_face_profiles
            WHERE company_id = NEW.company_id
              AND employee_id = NEW.employee_id
              AND is_active = TRUE
              AND is_deleted = FALSE
              AND consent_given = TRUE
              AND consent_withdrawn_at IS NULL
        ) INTO has_valid_consent;

        IF NOT has_valid_consent THEN
            RAISE EXCEPTION 'Cannot mark face verification MATCHED: employee (%) has no active consented face profile', NEW.employee_id;
        END IF;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_face_log_consent_guard
    BEFORE INSERT ON face_verification_logs
    FOR EACH ROW EXECUTE FUNCTION hr_block_withdrawn_face_verification();
