-- ==============================================================================
-- R1: Safe Rollback Script for Disposable / Dev Environments ONLY
-- ==============================================================================
DROP TRIGGER IF EXISTS trg_face_log_consent_guard ON face_verification_logs;
DROP TRIGGER IF EXISTS trg_payroll_item_protect ON payroll_items;
DROP TRIGGER IF EXISTS trg_payroll_run_protect ON payroll_runs;

DROP FUNCTION IF EXISTS hr_block_withdrawn_face_verification();
DROP FUNCTION IF EXISTS hr_protect_finalized_payroll_item();
DROP FUNCTION IF EXISTS hr_protect_finalized_payroll_run();
DROP FUNCTION IF EXISTS hr_set_updated_at() CASCADE;
DROP FUNCTION IF EXISTS hr_statutory_rule_key(statutory_rule_type_enum, VARCHAR) CASCADE;

DROP TABLE IF EXISTS hrms_audit_logs, hrms_inbox_events, hrms_outbox_events, notification_dispatch_logs,
    workforce_allocations, hr_requests, hr_announcements, hr_company_settings, payslips,
    payroll_accounting_postings, payroll_item_components, payroll_arrears, loan_repayments,
    payroll_items, fnf_settlements, payroll_runs, employee_loans, salary_advances, overtime_records,
    employee_salary_components, employee_salaries, salary_structure_components, salary_structures,
    salary_components, statutory_rule_configs, holidays, leave_ledger_entries, leave_applications,
    leave_balances, leave_types, leave_policies, biometric_device_logs, biometric_sync_history,
    employee_biometric_mappings, biometric_devices, face_verification_logs, employee_face_profiles,
    face_recognition_cameras, attendance_corrections, attendance_punches, attendance_records,
    employee_shifts, employee_employment_history, employee_documents, employee_emergency_contacts,
    employee_profiles, employees, shifts, designations, departments, branches CASCADE;

DROP TYPE IF EXISTS leave_ledger_tx_type_enum, posting_type_enum, integration_sync_status_enum,
    outbox_status_enum, payment_status_enum, payroll_run_status_enum, payroll_run_type_enum,
    statutory_rule_type_enum, salary_component_type_enum, holiday_type_enum, approval_status_enum,
    device_status_enum, biometric_connection_mode_enum, face_verification_status_enum,
    punch_source_enum, punch_type_enum, attendance_status_enum, employee_status_enum,
    employment_type_enum CASCADE;
