# HRMS Database Design Notes (`hrms_db`)

## 1. Design Principles & Compliance
- **Strict Service Isolation:** All 39 tables in `hrms_payroll_schema.dbml` belong exclusively to `hrms_db` (PostgreSQL 16). Every external service identifier (`company_id`, `organization_id`, `auth_user_id`, `workflow_transaction_id`, `account_journal_entry_id`, `account_cost_center_id`, etc.) is stored as a plain `uuid` column with DBML notes—never a cross-database foreign key.
- **Multi-Tenancy:** Every tenant-owned table carries `company_id uuid [not null]` with composite unique constraints `(company_id, code)` and leading `(company_id, ...)` indexes.
- **Standard Audit & Soft Delete Columns:** Core master and transactional tables include `created_at`, `updated_at`, `created_by`, `updated_by`, and `is_deleted` (append-only log/outbox/audit tables omit `is_deleted`).

---

## 2. Module Breakdown & Key Relationships

1. **Organization & Employee Management (8 tables):**
   - `branches`, `departments` (hierarchical `parent_department_id` + `account_cost_center_id`), `designations`
   - `employees` (auto-generated `employee_code`, optional `auth_user_id` link to `sso."user"`, `reporting_manager_id` self-FK, encrypted `pan_encrypted` & `bank_account_encrypted`)
   - `employee_profiles` (1:1 personal details, blood group, address), `employee_emergency_contacts` (1:N), `employee_documents` (1:N secure storage metadata + verification), `employee_employment_history` (promotions, transfers, resignation, termination audit).
2. **Attendance & Shift Management (5 tables):**
   - `shifts`, `employee_shifts` (effective-dated shift assignment)
   - `attendance_records` (1 row per `(company_id, employee_id, attendance_date)` summarizing status, `check_in_time`, `check_out_time`, `working_hours`, `overtime_hours`, `late_minutes`, `early_departure_minutes`, `is_locked`)
   - `attendance_punches` (normalized IN/OUT punch stream from Face Camera, Biometric, Web ESS, or Manual with `idempotency_key` to prevent duplicate punches)
   - `attendance_corrections` (links to `workflow_transaction_id` for admin/manager approval).
3. **Face Recognition Attendance (3 tables):**
   - `face_recognition_cameras` (branch-mapped camera/kiosk registration, `device_secret_encrypted`)
   - `employee_face_profiles` (stores AES-256-GCM `embedding_encrypted` + `template_hash` + `consent_given` + `consent_timestamp` — **no raw face images stored in DB**)
   - `face_verification_logs` (records `liveness_passed`, `confidence_score`, `verification_status` `MATCHED|UNREGISTERED|SPOOF_REJECTED|DUPLICATE_IGNORED`, `punch_id`).
4. **Fingerprint Biometric Attendance (4 tables):**
   - `biometric_devices` (vendor-agnostic: `manufacturer`, `model`, `serial_number`, `connection_mode` `API_POLL|PUSH_WEBHOOK|SDK_BRIDGE|CSV_IMPORT`, `api_key_encrypted`, `status`)
   - `employee_biometric_mappings` (maps `employee_id` <-> `(device_id, biometric_user_id)` / `card_number`)
   - `biometric_device_logs` (raw punch payload, `offline_batch_id`, `idempotency_key`, `processing_status`)
   - `biometric_sync_history` (per-sync counts, errors, and timestamps).
5. **Leave & Holiday Management (6 tables):**
   - `leave_policies`, `leave_types`, `leave_balances` (year-scoped `allocated_days`, `used_days`, `pending_days`, `carried_forward_days`), `leave_accrual_logs`, `leave_applications` (with `workflow_transaction_id`), `holidays` (company-wide or branch-specific).
6. **Payroll & India Statutory Rules (14 tables):**
   - `statutory_rule_configs` (effective-dated JSONB/JSON rules for PF, ESI, PT state slabs, TDS regimes—never hardcoded)
   - `salary_structures`, `salary_components`, `salary_structure_components`
   - `employee_salaries` (effective-dated CTC + `is_current` + `revision_reason`), `employee_salary_components`
   - `overtime_records`, `salary_advances`, `employee_loans`, `loan_repayments`
   - `payroll_runs` (`DRAFT -> PENDING_APPROVAL -> APPROVED -> PAID`, `workflow_transaction_id`, `account_journal_entry_id`), `payroll_items`, `payroll_item_components`, `payslips`.
7. **ESS, Settings & Microservice Reliability (6 tables):**
   - `hr_company_settings`, `hr_announcements`, `hr_requests` (ESS tickets/requests)
   - `hrms_outbox_events`, `hrms_inbox_events`, `hrms_audit_logs`.
