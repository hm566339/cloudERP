# Microservice Integration Map (`hrms-service` <-> Existing Ecosystem)

The proposed **HR & Payroll Service (`hrms-service`, database `hrms_db`)** strictly obeys database-per-service isolation: **zero cross-database foreign keys and zero direct DB queries to other services**.

---

## 1. Synchronous API Integration Map

| Direction | Endpoint / Contract | Auth / Security | Purpose |
|---|---|---|---|
| `gateway_service` -> `hrms-service` | `/api/hr/**` (registered in `ERP_System` `ModuleBootstrap` -> `ModuleRoute`) | RS256 JWT validated by `JwtAuthenticationFilter`; forwards `X-USER-ID`, `X-COMPANY-ID`, `X-ORGANIZATION-ID`, `X-ROLES` | Unified ingress & tenant routing |
| `hrms-service` -> `ERP_System` | `POST /api/sso/token/verify`, `GET /api/sso/users/{id}`, `GET /api/sso/company/company-verify` | Bearer JWT / `X-Service-Token` | Token verification & linking `employees.auth_user_id` to SSO login accounts |
| `hrms-service` -> `workflow-service` | `POST /api/v1/workflow/transactions/submit` | Bearer JWT / `X-Company-Id` | Submit Leave Applications, Attendance Corrections, Salary Advances, and Payroll Runs for multi-stage approval |
| `workflow-service` -> `hrms-service` | `POST /api/hr/workflow/callback` | `X-Workflow-Secret` header | Async callback (`WORKFLOW_APPROVED`, `WORKFLOW_REJECTED`, `WORKFLOW_RETURNED`) updating HRMS approval status |
| `hrms-service` -> `account-main` | `POST /api/account/integration/hr/journals` (or existing GL journal integration pattern matching `manufacturing`) | Internal service auth / JWT + `idempotency_key` | Post approved monthly payroll, PF/ESI/PT/TDS liabilities, and salary disbursement entries to `gl_journal_entry` |
| `hrms-service` -> `communication-service` | `POST /api/communication/v1/messages` & `POST /api/communication/v1/notifications` | `X-Service-Token` + `X-Company-Id` | Dispatch payslip PDFs, leave decisions, employee onboarding (`EMPLOYEE_PROVISIONING`), and HR announcements |
| `sales-crm` -> `hrms-service` | `GET /api/hr/employees/by-user/{authUserId}` / Incentive feed | JWT / `X-Service-Token` | Resolve sales rep employee metadata or export `OPPORTUNITY_WON` commission/incentive items to `payroll_runs` |
| `manufacturing` -> `hrms-service` | `GET /api/hr/attendance/shift-roster` | JWT / `X-Service-Token` | Check operator shift schedules and attendance availability for `production_order` / `manufacturing_operation_record` |

---

## 2. Asynchronous Event-Driven Integration (Transactional Outbox + RabbitMQ)

`hrms_db` includes `hrms_outbox_events` and `hrms_inbox_events` for guaranteed at-least-once delivery and idempotent consumption:

| Event Type | Producer | Consumer(s) | Payload / Reference IDs |
|---|---|---|---|
| `HR_EMPLOYEE_ONBOARDED` | `hrms-service` (`hrms_outbox_events`) | `communication-service`, `ERP_System` | `employee_id`, `auth_user_id`, `company_id`, `department_id`, `branch_id` |
| `HR_EMPLOYEE_EXITED` | `hrms-service` (`hrms_outbox_events`) | `ERP_System`, `sales-crm` | `employee_id`, `auth_user_id`, `last_working_date`, `status` (disable/reassign access) |
| `HR_PAYROLL_APPROVED` | `hrms-service` (`hrms_outbox_events`) | `account-main`, `communication-service` | `payroll_run_id`, `idempotency_key`, `total_gross`, `pf_total`, `esi_total`, `pt_total`, `tds_total`, `net_payable`, `cost_center_breakdown` |
| `HR_PAYSLIP_GENERATED` | `hrms-service` (`hrms_outbox_events`) | `communication-service` | `payslip_id`, `employee_id`, `auth_user_id`, `month`, `year` |
| `HR_LEAVE_DECIDED` | `hrms-service` (`hrms_outbox_events`) | `communication-service`, `manufacturing` | `leave_application_id`, `employee_id`, `from_date`, `to_date`, `status` |
| `OPPORTUNITY_WON` / `INCENTIVE_EARNED` | `sales-crm` | `hrms-service` (`hrms_inbox_events`) | `opportunity_id`, `owner_user_id`, `incentive_amount`, `idempotency_key` |

---

## 3. External Service ID Mapping Summary

| Column in `hrms_db` | Authoritative Owner | Target Table in Owner DB |
|---|---|---|
| `company_id` | `ERP_System` (`sso`) | `company.id` |
| `organization_id` | `ERP_System` (`sso`) | `organization.id` |
| `auth_user_id` | `ERP_System` (`sso`) | `"user".id` |
| `account_cost_center_id` | `account-main` (`account`) | `gl_journal_line.cost_center_id` |
| `account_expense_account_id` / `account_liability_account_id` | `account-main` (`account`) | `chart_of_account.id` |
| `account_journal_entry_id` | `account-main` (`account`) | `gl_journal_entry.id` |
| `workflow_transaction_id` | `workflow-service` (`workflow_db`) | `workflow_transaction.id` |
| `communication_notification_id` | `communication-service` (`communication_db`) | `notification_request.id` |
| `inventory_warehouse_id` | `inventory` (`inventory`) | `warehouse.id` |
| `manufacturing_order_id` | `manufacturing` (`manufacturing`) | `production_order.id` |
