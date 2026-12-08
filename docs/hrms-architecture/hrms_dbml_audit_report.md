# HRMS & Payroll DBML Integration Audit Report

**Audited Source:** [hrms_payroll_schema.dbml](file:///d:/final2/finalcode1/finalcode1/deploy-project/docs/hrms-architecture/hrms_payroll_schema.dbml)  
**Target Database:** `hrms_db` (PostgreSQL 16)  
**Corrected Output:** [hrms_payroll_schema_final.dbml](file:///d:/final2/finalcode1/finalcode1/deploy-project/docs/hrms-architecture/hrms_payroll_schema_final.dbml)  
**Audit Scope:** Cross-checked against all 8 existing microservices in `d:\final2\finalcode1\finalcode1\deploy-project` (`ERP_System`, `gateway_service`, `account-main`, `sales-crm`, `inventory`, `manufacturing`, `workflow-service`, `communication-service`).

---

## 1. Executive Summary & Critical Issues

The baseline DBML (`48` tables, `16` enums, `75` internal refs) correctly avoids cross-database foreign keys and raw biometric image storage. However, the audit identified **7 critical architectural/data-integrity issues** and **6 moderate gaps** that must be resolved before generating Flyway migrations:

| Severity | ID | Issue | Impact | Resolution in `hrms_payroll_schema_final.dbml` |
|---|---|---|---|---|
| **CRITICAL** | `AUD-01` | Single-column FKs (`ref: > table.id`) do not enforce `company_id` matching | Allows accidental cross-tenant links between Company A's employees and Company B's departments/shifts/payroll | Added `unique (company_id, id)` on parent tables and composite FKs `(company_id, fk_id) -> parent(company_id, id)` |
| **CRITICAL** | `AUD-02` | `hrms_inbox_events.processed_at` is `NOT NULL DEFAULT CURRENT_TIMESTAMP` | Marks unprocessed/failed inbox events as already processed on insert | Added `received_at` (`NOT NULL`), made `processed_at` nullable, added `retry_count` & `next_retry_at` |
| **CRITICAL** | `AUD-03` | `payroll_runs` unique constraint `(company_id, payroll_month, payroll_year)` | Blocks off-cycle payrolls, bonus runs, F&F settlements, and re-runs after cancellation | Added `run_type` (`REGULAR`, `OFF_CYCLE`, `BONUS`, `FNF_SETTLEMENT`, `ADJUSTMENT`) + `run_number` and unique `(company_id, payroll_year, payroll_month, run_type, run_number)` |
| **CRITICAL** | `AUD-04` | Single `account_journal_entry_id` on `payroll_runs` | Cannot track journal reversals, partial retries, or adjustment postings | Added `payroll_accounting_postings` table (`ORIGINAL`, `REVERSAL`, `ADJUSTMENT`) |
| **CRITICAL** | `AUD-05` | Missing India employer contributions, LWF, Gratuity, Arrears & F&F fields | Incomplete statutory accounting & Indian payroll compliance | Added `employer_pf_contribution`, `employer_esi_contribution`, `lwf_employee_deduction`, `lwf_employer_contribution`, `gratuity_accrual`, `arrears_pay`, plus `fnf_settlements` & `payroll_arrears` |
| **HIGH** | `AUD-06` | `departments.account_cost_center_id` & `workforce_allocations.work_center_id` lack target master tables in existing services | `account-main` has no `cost_center` master table; `manufacturing` has no `work_center` or `job_card` table | Documented as verified external gaps; retained as nullable un-constrained external UUIDs with sync status |
| **HIGH** | `AUD-07` | Face consent withdrawal & multiple IN/OUT punches per shift | No `consent_withdrawn_at` on `employee_face_profiles`; single `check_in`/`check_out` loses multiple punch pairs & midnight-crossing shift anchors | Added `consent_withdrawn_at` / `revocation_reason` on `employee_face_profiles`; added `shift_start_at`/`shift_end_at` & `total_punch_count` on `attendance_records`, plus `punch_sequence` on `attendance_punches` |

---

## 2. External Service Reference Verification Report

| HRMS Column | Target Service & DB | Verified in Codebase? | Notes & Gaps |
|---|---|---|---|
| `employees.auth_user_id`, `hrms_audit_logs.actor_user_id`, `created_by`, `updated_by`, `approved_by` | `ERP_System` (`sso."user".id`) | **VERIFIED** | `ERP_System` owns `"user"`, `company`, `organization`, `role`, `feature_permission`. No credentials/roles duplicated. |
| `salary_components.account_gl_code_id` | `account-main` (`account.chart_of_account.id`) | **VERIFIED** | `chart_of_account` exists in `account-main`. |
| `payroll_runs.account_journal_entry_id` / `payroll_accounting_postings.account_journal_entry_id` | `account-main` (`account.gl_journal_entry.id`) | **PARTIAL (Endpoint Gap)** | `SourceModule.PAYROLL` exists in `SourceModule.java`, but `POST /api/account/integration/payroll/journals` does **not** exist yet (only `/api/account/integration/manufacturing/journals` exists). |
| `departments.account_cost_center_id` | `account-main` (`gl_journal_line.cost_center_id`) | **PARTIAL (Master Gap)** | `gl_journal_line` and `purchase_requisition` have `cost_center_id` UUID columns, **but no `cost_center` master table or CRUD API exists in `account-main`**. |
| `*.workflow_transaction_id` (`leave_applications`, `attendance_corrections`, `salary_advances`, `payroll_runs`, `hr_requests`) | `workflow-service` (`workflow_db.workflow_transaction.id`) | **VERIFIED** | Matches `POST /api/v1/workflow/transactions/submit` and `WorkflowCallbackPayload`. |
| `payslips.communication_notification_id`, `notification_dispatch_logs.communication_request_id` | `communication-service` (`communication_db.notification_request.id`) | **VERIFIED** | Matches `POST /api/communication/v1/messages` & `GET /api/communication/v1/messages/{id}`. |
| `workforce_allocations.manufacturing_operation_id` | `manufacturing` (`manufacturing_operation_record.id`) | **VERIFIED** | Exists via `V1_2__add_manufacturing_operation_record.sql`. |
| `workforce_allocations.manufacturing_order_id` | `manufacturing` (`production_order.id`) | **VERIFIED** | Exists in `manufacturing.dbml` and `/api/manufacturing/production-orders`. |
| `workforce_allocations.work_center_id` | `manufacturing` (planned) | **NOT VERIFIED / GAP** | **Confirmed missing:** `manufacturing` has **no `work_center` or `job_card` table/API**. |
| `branches.inventory_warehouse_id` | `inventory` (`inventory.warehouse.id`) | **VERIFIED** | Exists in `inventory` (`GET /api/inventory/warehouses`). |

---

## 3. Table-by-Table Issues & Structural Audit

1. **`branches`, `departments`, `designations`, `shifts`, `employees`:**
   - Missing `unique (company_id, id)` for composite multi-tenant FKs.
   - `shifts` was declared after `employees` in the baseline DBML despite `employees.default_shift_id` referencing `shifts.id`; reordered `shifts` before `employees`.
   - `departments.head_employee_id` lacked an explicit `Ref:` to `employees.id` (added as standalone `Ref:` after both tables to avoid forward-reference errors).
2. **`attendance_records` & `attendance_punches`:**
   - Added `shift_start_at` and `shift_end_at` timestamps to anchor night shifts crossing midnight, plus `total_punch_count` and `is_missing_punch` flag for exception reporting.
   - Added `punch_sequence` on `attendance_punches` to order multiple IN/OUT punches per day.
3. **`employee_face_profiles`:**
   - Added `consent_withdrawn_at`, `revoked_by`, and `revocation_reason` so consent withdrawal cleanly deactivates biometric templates without deleting audit history.
4. **`payroll_runs`, `payroll_items`, `payroll_accounting_postings`, `fnf_settlements`, `payroll_arrears`:**
   - Replaced rigid `(company_id, payroll_month, payroll_year)` uniqueness with `(company_id, payroll_year, payroll_month, run_type, run_number)`.
   - Added `employer_pf_contribution`, `employer_esi_contribution`, `lwf_employee_deduction`, `lwf_employer_contribution`, `gratuity_accrual`, `arrears_pay`, `fnf_settlement_id` on `payroll_items`.
   - Added `payroll_accounting_postings` for balanced GL journal tracking, retries, and reversals.
   - Added `fnf_settlements` and `payroll_arrears` for Indian Full & Final settlements and retrospective salary revision arrears.
5. **`hrms_outbox_events` & `hrms_inbox_events`:**
   - Fixed `hrms_inbox_events.processed_at` (now nullable) + added `received_at`, `retry_count`, `next_retry_at`.
   - Added `event_version` and `partition_key` on `hrms_outbox_events` for ordered delivery.

---

## 4. Service Ownership & Missing API/Event Contracts

- **Ownership:** `ERP_System` (Auth/Tenants) | `hrms-service` (Employees, Org, Attendance, Face/Biometric, Leave, Payroll) | `account-main` (COA, GL Journals) | `workflow-service` (Approvals) | `communication-service` (Notifications) | `manufacturing` (Production Orders/Operations) | `inventory` (Warehouses) | `sales-crm` (Leads/Opportunities).
- **Missing Contracts to Implement in Phase 4:**
  1. `account-main`: `POST /api/account/integration/payroll/journals` (and `POST /api/account/integration/payroll/journals/reverse`), plus optional `cost_center` master API if cost-center validation is desired.
  2. `communication-service`: Add `HR_PAYSLIP_READY`, `HR_LEAVE_DECIDED`, `HR_ATTENDANCE_ALERT` to `TemplateCode` and Thymeleaf templates.
  3. `ERP_System`: Register `HR` module (`/api/hr/**`) in `ModuleBootstrap` and HR features in `FeatureBootstrap`.
  4. `manufacturing`: Add `work_center` master table/API before enabling live `work_center_id` validation (until then, validate `manufacturing_operation_id` / `manufacturing_order_id`).

---

## 5. Multi-Tenant Integrity & Security Summary

- Every tenant-scoped table in `hrms_payroll_schema_final.dbml` enforces `company_id uuid [not null]`.
- Parent tables expose `unique (company_id, id)` and child tables use composite FKs `(company_id, <parent>_id) -> <parent>(company_id, id)`, making cross-company foreign-key references impossible at the PostgreSQL constraint layer.
- Sensitive fields (`pan_encrypted`, `bank_account_encrypted`, `embedding_encrypted`, `device_secret_encrypted`, `api_key_encrypted`) remain AES-256-GCM encrypted; zero raw face/fingerprint images are stored.
