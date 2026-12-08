# HRMS & Payroll Final Schema Audit Report (Gate 1)

**Source Schema Audited:** [hrms_payroll_schema_final.dbml](file:///d:/final2/finalcode1/finalcode1/deploy-project/docs/hrms-architecture/hrms_payroll_schema_final.dbml)  
**Corrected Output Schema:** [HRMS_CORRECTED_FINAL_SCHEMA.dbml](file:///d:/final2/finalcode1/finalcode1/deploy-project/docs/hrms-architecture/HRMS_CORRECTED_FINAL_SCHEMA.dbml)  
**Target Engine:** PostgreSQL 16 (`hrms_db`) | **Migration Framework:** Flyway (matching `ERP_System`, `account-main`, `sales-crm`, `workflow-service`, `communication-service`)

---

## 1. Repository Discovery Summary (Phase 0)

- **Stack:** Java 17, Spring Boot `4.0.3`–`4.1.1`, Spring Security, Spring Data JPA, Flyway, PostgreSQL 16 (`erp-db` in `docker-compose.yml`), RabbitMQ 3.13 (`erp-rabbitmq`), Spring Cloud Gateway (`gateway_service:8080`).
- **Verified External Services:**
  - **Auth (`ERP_System`, `sso`):** Owns `organization`, `company`, `"user"`, `role`, `feature_permission`, RS256 JWTs (`POST /api/sso/token/verify`).
  - **Account (`account-main`, `account`):** Owns `chart_of_account`, `gl_journal_entry` (`SourceModule.PAYROLL` exists), `gl_journal_line` (has `branch_id`, `department_id`, `cost_center_id` UUIDs; **GAP:** no `cost_center` master table and no `/api/account/integration/payroll/journals` endpoint yet).
  - **Workflow (`workflow-service`, `workflow_db`):** Owns `workflow_transaction`, `workflow_task`, `POST /api/v1/workflow/transactions/submit`, and signed `X-Workflow-Secret` callbacks (`WorkflowCallbackPayload`).
  - **Communication (`communication-service`, `communication_db`):** Owns `notification_request`, `POST /api/communication/v1/messages` (`X-Service-Token`), `TemplateCode.EMPLOYEE_PROVISIONING` (**GAP:** HR payroll/leave templates not yet added).
  - **Manufacturing (`manufacturing`, `manufacturing`):** Owns `production_order`, `manufacturing_operation_record` (**GAP:** no `work_center` or `job_card` table/API exists).
  - **Inventory (`inventory`, `inventory`):** Owns `warehouse` (`GET /api/inventory/warehouses`).

---

## 2. Categorized Schema Audit Findings

| Severity | ID | Table / Field | Problem | Business Impact | Recommended Correction | Status |
|---|---|---|---|---|---|---|
| **CRITICAL** | `F-01` | `payroll_items`, `payroll_runs` | Missing immutable `salary_snapshot_json` and `statutory_snapshot_json` + `calculation_version` | Editing `employee_salaries` or `statutory_rule_configs` later destroys reproducibility of approved historical payrolls | Add `calculation_version` on `payroll_runs` and `salary_snapshot_json` + `statutory_snapshot_json` (`jsonb`) on `payroll_items` | **Fixed in Corrected DBML** |
| **CRITICAL** | `F-02` | `branches`, `departments`, `designations`, `shifts`, `employees`, `leave_types`, `salary_components`, `salary_structures`, `employee_loans`, `biometric_devices`, `face_recognition_cameras` | Unique constraints `(company_id, code)` / `(company_id, work_email)` are full-table instead of partial `WHERE is_deleted = false` | Soft-deleting an entity permanently blocks reusing its code or email | Document & enforce PostgreSQL partial unique indexes `WHERE is_deleted = false` | **Fixed in Corrected DBML** |
| **CRITICAL** | `F-03` | `employee_salaries` (`is_current`), `employee_face_profiles` (`is_active`) | No partial unique index enforcing at most 1 active/current record per employee | Concurrent requests can create two `is_current = true` salaries or two active face profiles | Add partial unique index `(company_id, employee_id) WHERE is_current = true AND is_deleted = false` and `(company_id, employee_id) WHERE is_active = true AND is_deleted = false` | **Fixed in Corrected DBML** |
| **HIGH** | `F-04` | All timestamp columns (`punch_time`, `check_in_time`, `check_out_time`, `attempted_at`, `performed_at`, `created_at`, `updated_at`) | Used `timestamp` (without time zone) | Daylight-saving or multi-branch timezone shifts corrupt punch ordering and payroll cutoffs | Convert all instant/event timestamps to PostgreSQL 16 **`timestamptz`** | **Fixed in Corrected DBML** |
| **HIGH** | `F-05` | `employee_biometric_mappings` | `unique (company_id, device_id, biometric_user_id)` with nullable `device_id` | Standard PostgreSQL `UNIQUE` treats `NULL`s as distinct, allowing duplicate global mappings | Use PostgreSQL 16 `UNIQUE NULLS NOT DISTINCT` / partial unique index | **Fixed in Corrected DBML** |
| **HIGH** | `F-06` | `employee_employment_history` | `from_branch_id`, `to_branch_id`, `from_department_id`, `to_department_id`, `from_designation_id`, `to_designation_id` have no FKs | Allows dangling or cross-company org references in employment history | Add composite FKs `(company_id, ...)` to `branches`, `departments`, `designations` | **Fixed in Corrected DBML** |
| **HIGH** | `F-07` | `payroll_accounting_postings`, `payroll_items`, `leave_applications` | Missing `CHECK` constraints (`total_debit = total_credit`, `net_pay >= 0`, `to_date >= from_date`) | Invalid negative net pay, unbalanced journals, or inverted leave dates could be persisted | Add explicit PostgreSQL `CHECK` constraints in migrations and DBML notes | **Fixed in Corrected DBML** |
| **MEDIUM** | `F-08` | `payroll_item_components` | Missing unique constraint on `(payroll_item_id, component_code)` and missing `is_deleted` / `created_at` | Duplicate component rows could be inserted for the same payroll item | Add unique `(payroll_item_id, component_code)` and `created_at timestamptz` | **Fixed in Corrected DBML** |
| **MEDIUM** | `F-09` | `employee_shifts` | No overlap prevention / `effective_to >= effective_from` check | Overlapping primary shift assignments cause ambiguous late/OT calculation | Add `CHECK (effective_to IS NULL OR effective_to >= effective_from)` and exclusion/partial index guidance | **Fixed in Corrected DBML** |
| **MEDIUM** | `F-10` | `hrms_outbox_events` | Index `(status, next_retry_at)` omits `created_at` | FIFO ordering under `FOR UPDATE SKIP LOCKED` requires `(status, next_retry_at, created_at)` | Updated index to `(status, next_retry_at, created_at)` | **Fixed in Corrected DBML** |
| **LOW** | `F-11` | `departments.account_cost_center_id`, `workforce_allocations.work_center_id` | Target master tables do not exist in `account-main` or `manufacturing` | External IDs cannot be validated via CRUD master APIs yet | Documented as `UNVERIFIED / INTEGRATION GAP`; kept as nullable external `uuid` | **Documented** |
| **INFO** | `F-12` | Mutable tables (`updated_at`) | DBML `default: CURRENT_TIMESTAMP` only sets `updated_at` on `INSERT` | `UPDATE` statements require a PostgreSQL trigger to auto-refresh `updated_at` | Include `hr_set_updated_at()` trigger in Gate 4 PostgreSQL 16 migration | **Planned for Gate 4** |

---

## 3. Gate 1 & Gate 2 Readiness

- All `CRITICAL` and `HIGH` schema issues (`F-01` through `F-07`) are resolved in [HRMS_CORRECTED_FINAL_SCHEMA.dbml](file:///d:/final2/finalcode1/finalcode1/deploy-project/docs/hrms-architecture/HRMS_CORRECTED_FINAL_SCHEMA.dbml).
- Ready for your review of **Gate 1 & Gate 2** before proceeding to **Gate 3** (integration contracts & payroll/accounting design docs) and **Gate 4** (PostgreSQL 16 Flyway migrations).
