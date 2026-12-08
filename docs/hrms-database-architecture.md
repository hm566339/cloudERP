# HRMS Database Architecture (`hrms_db`)

- **Engine:** PostgreSQL 16 (`pgcrypto`, `btree_gist`) | **51 Tables**, **19 Enums**
- **Primary Schema:** [HRMS_CORRECTED_FINAL_SCHEMA.dbml](file:///d:/final2/finalcode1/finalcode1/deploy-project/docs/hrms-architecture/HRMS_CORRECTED_FINAL_SCHEMA.dbml) | [HRMS_POSTGRESQL_16_SCHEMA.sql](file:///d:/final2/finalcode1/finalcode1/deploy-project/docs/hrms-architecture/HRMS_POSTGRESQL_16_SCHEMA.sql)
- **External References (No Cross-DB FKs):**
  - `ERP_System` (`sso`): `company_id`, `organization_id`, `employees.auth_user_id`, `actor_user_id`, `created_by`, `updated_by`, `approved_by`.
  - `account-main` (`account`): `salary_components.account_gl_code_id` (`chart_of_account.id`), `payroll_accounting_postings.external_journal_entry_id` (`gl_journal_entry.id`), `departments.account_cost_center_id` (**GAP:** no `cost_center` master table in `account-main`).
  - `workflow-service` (`workflow_db`): `workflow_transaction_id` on `leave_applications`, `attendance_corrections`, `salary_advances`, `payroll_runs`, `hr_requests`.
  - `communication-service` (`communication_db`): `payslips.communication_notification_id`, `notification_dispatch_logs.communication_request_id`.
  - `manufacturing`: `workforce_allocations.manufacturing_operation_id`, `manufacturing_order_id`, `work_center_id` (**GAP:** no `work_center` master table in `manufacturing`).
  - `inventory`: `branches.inventory_warehouse_id` (`warehouse.id`).
- **Salary Source of Truth:** `employee_salaries` (`ctc_monthly`, effective-dated) + `employee_salary_components` (normalized component breakdown) is the single authoritative salary source; redundant fixed columns were removed.
