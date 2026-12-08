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
