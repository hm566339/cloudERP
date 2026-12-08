# HRMS & Payroll Microservice — Integration Design & Contracts

**Target Service:** Independent `hrms-service` (`hrms_db`, PostgreSQL 16)  
**Architecture Principle:** Database-per-service isolation, zero cross-database foreign keys, outbox/inbox reliability, and reuse of existing `ERP_System` (Auth), `gateway_service`, `account-main`, `workflow-service`, `communication-service`, and `manufacturing` patterns.

---

## 1. High-Level Integration Architecture

```mermaid
flowchart LR
    UI["ERP React Frontend"] -->|HTTPS + JWT| GW["gateway_service :8080"]
    GW -->|"/api/sso/**"| AUTH["ERP_System (sso) :8090"]
    GW -->|"/api/hr/**"| HRMS["hrms-service (hrms_db)"]

    HRMS -->|"Verify JWT / Fetch Users"| AUTH
    HRMS -->|"Submit Leave / Correction / Payroll"| WF["workflow-service (workflow_db) :8083"]
    WF -->|"Async Callback (X-Workflow-Secret)"| HRMS
    HRMS -->|"Outbox -> Post Payroll GL Journals"| ACC["account-main (account) :8080"]
    HRMS -->|"Outbox -> Dispatch Alerts & Payslips"| COMM["communication-service (communication_db) :8084"]
    MFG["manufacturing (manufacturing) :8085"] -->|"Shift & Workforce Availability"| HRMS
    CRM["sales-crm (crm_db) :8086"] -->|"OPPORTUNITY_WON Incentives"| HRMS
```

---

## 2. Auth Service (`ERP_System`) Integration

- **Single Source of Truth:** `ERP_System` (`sso."user"`, `sso.role`, `sso.feature_permission`, `sso.company`, `sso.organization`).
- **Employee Mapping:** `hrms_db.employees.auth_user_id` stores `sso."user".id` as a nullable external `uuid` (supporting employees who do not yet have an ERP login). No passwords, hashes, sessions, or role tables are duplicated in `hrms_db`.
- **Security Flow:**
  1. `gateway_service` (`JwtAuthenticationFilter`) validates RS256 JWT (`public_key.pem`) and injects `X-USER-ID`, `X-COMPANY-ID`, `X-ORGANIZATION-ID`, `X-ROLES`, `X-SCOPE`.
  2. `hrms-service` validates tokens via `POST /api/sso/token/verify` (matching `account-main` `AuthenticationFilter` & `SsoAuthorizationManager`), enforces `company_id` tenant isolation, and for ESS endpoints (`/api/hr/ess/**`) verifies `employees.auth_user_id == CurrentUserContext.getUserId()`.
- **Lifecycle Sync:**
  - When an employee is terminated/resigned (`HR_EMPLOYEE_EXITED`), `hrms-service` emits an outbox event so an admin or integration hook can deactivate `sso."user"` without `hrms-service` mutating `sso` tables directly.
  - If an Auth user is deactivated in `ERP_System`, subsequent JWT verification fails closed (`401/403`), while historical HR/payroll records remain intact.

---

## 3. Account Service (`account-main`) Integration

- **Ownership:** `hrms-service` owns payroll calculation; `account-main` owns `chart_of_account`, `gl_journal_entry`, and `gl_journal_line`.
- **Existing Pattern Reused:** Matches `ManufacturingAccountingIntegrationController` (`POST /api/account/integration/manufacturing/journals`) and `SourceModule.PAYROLL` (already present in `SourceModule.java`!).
- **Proposed Backward-Compatible Endpoint on `account-main`:** `POST /api/account/integration/payroll/journals`
- **Journal Mapping & Balanced Entry Rules:**
  - **Debits:** Basic Salary Expense, HRA & Allowances Expense, Employer PF Contribution Expense, Employer ESI Contribution Expense (`chart_of_account.id` mapped per `salary_components.account_gl_code_id`, tagged with `branch_id`, `department_id`, `cost_center_id`).
  - **Credits:** Net Salary Payable, PF Payable, ESI Payable, Professional Tax Payable, TDS Payable, Salary Advance Recovery, Employee Loan Recovery.
  - **Invariant:** `SUM(debit_amount) == SUM(credit_amount)` enforced before submission and inside `account-main`.
- **Sample Payload (`POST /api/account/integration/payroll/journals`):**
```json
{
  "companyId": "11111111-1111-1111-1111-111111111111",
  "sourceModule": "PAYROLL",
  "sourceId": "22222222-2222-2222-2222-222222222222",
  "eventType": "PAYROLL_APPROVED",
  "idempotencyKey": "PAYROLL:11111111:2026-12:V1",
  "correlationId": "corr-9f8e7d6c",
  "voucherDate": "2026-12-31",
  "lines": [
    { "accountId": "gl-salary-exp", "debitAmount": 500000.00, "creditAmount": 0.00, "departmentId": "dept-1", "branchId": "br-1", "costCenterId": "cc-1" },
    { "accountId": "gl-pf-payable", "debitAmount": 0.00, "creditAmount": 36000.00 },
    { "accountId": "gl-salary-payable", "debitAmount": 0.00, "creditAmount": 464000.00 }
  ]
}
```
- **Lifecycle, Retry & Reversal:** Only `APPROVED` payroll runs can transition `accounting_status` (`NOT_STARTED -> PENDING -> SYNCED`). Failed postings stay in `hrms_outbox_events` with exponential backoff, recording `accounting_retry_count`, `accounting_last_error`, and `account_journal_entry_id`. Corrections after posting create a new adjustment/reversal journal (`eventType: "PAYROLL_REVERSAL"`)—never mutating posted GL entries.

---

## 4. Workflow Service (`workflow-service`) Integration

- **Existing Contract Reused:**
  - Submit: `POST /api/v1/workflow/transactions/submit` (with `companyId`, `moduleName: "HR"`, `documentType`, `documentId`, `callbackUrl: "https://.../api/hr/workflow/callback"`).
  - Callback (`WorkflowCallbackPayload`): receives `transactionId`, `companyId`, `documentType`, `documentId`, `eventType` (`WORKFLOW_APPROVED`, `WORKFLOW_REJECTED`, `WORKFLOW_CANCELLED`, `WORKFLOW_RETURNED`, `WORKFLOW_STAGE_CHANGED`), `status`, `actionByUserId`, `comments`, verified via `X-Workflow-Secret` header.
- **Integrated Flows:**
  1. **Leave Approval (`documentType: "HR_LEAVE"`):** Balance `pending_days` is reserved on submit; `used_days` is deducted **only** on `WORKFLOW_APPROVED` and released on `WORKFLOW_REJECTED`/`WORKFLOW_CANCELLED`.
  2. **Attendance Correction (`documentType: "HR_ATTENDANCE_CORRECTION"`):** On `WORKFLOW_APPROVED`, `attendance_records` is updated and working/overtime hours recalculated.
  3. **Payroll Run (`documentType: "HR_PAYROLL"`):** `DRAFT -> PENDING_APPROVAL -> APPROVED`. Rejected runs return to `DRAFT` for correction and resubmission; only `APPROVED` triggers accounting outbox.
- **Idempotency & Out-of-Order Guard:** Callback handler checks `workflow_transaction_id` + current state in `hrms_inbox_events` (`uq_hrms_inbox_idempotency`) and ignores duplicate or stale terminal transitions.

---

## 5. Communication Service (`communication-service`) Integration

- **Existing Contract Reused:** `POST /api/communication/v1/messages` (with `X-Service-Token` + `X-Company-Id`), `POST /api/communication/v1/notifications`, and existing `TemplateCode.EMPLOYEE_PROVISIONING` (plus new HR/Payroll templates such as `HR_PAYSLIP_READY`, `HR_LEAVE_DECIDED`, `HR_ATTENDANCE_ALERT`).
- **Security Rule:** Notification payloads **never** contain net pay, CTC, bank details, or payslip PDF bytes—only employee name, period, and an authenticated portal link (`/erp/hr/ess?tab=payslips&payslipId=...`).
- **Sample Event Payload (`hrms_outbox_events` -> `communication-service`):**
```json
{
  "companyId": "11111111-1111-1111-1111-111111111111",
  "channel": "EMAIL",
  "templateCode": "HR_PAYSLIP_READY",
  "recipient": "employee@company.com",
  "idempotencyKey": "PAYSLIP_NOTIF:ps-202612-EMP001",
  "correlationId": "corr-1a2b3c4d",
  "variables": {
    "employeeName": "Amit Verma",
    "period": "December 2026",
    "portalUrl": "https://www.mark2.in/erp/hr/ess?tab=payslips"
  }
}
```
- Tracking is stored in `notification_dispatch_logs` (`communication_request_id`, `dispatch_status`, `retry_count`, `last_error_message`).

---

## 6. Manufacturing Service (`manufacturing`) & Gap Analysis

- **Verified Codebase Gap:** `manufacturing` currently has 20 tables (`production_order`, `manufacturing_operation_record`, `manufacturing_outbox`, etc.) and **does not yet have `work_center` or `job_card` tables**.
- **Design Solution:** `hrms_db.workforce_allocations` stores `work_center_id`, `manufacturing_operation_id`, and `manufacturing_order_id` as external `uuid` references (no cross-DB FKs) with `sync_status` and `last_synced_at`.
  - `manufacturing` consumes read-only shift/availability via `GET /api/hr/attendance/shift-roster` without modifying HR salary/leave/personal data.
  - `hrms-service` validates `work_center_id` via Manufacturing API once `work_center` endpoints are added, or validates `manufacturing_operation_id` against existing `/api/manufacturing/production-orders`.

---

## 7. Missing Dependencies, Gaps & Production Deployment Checklist

1. **Database Provisioning:** Add `CREATE DATABASE hrms_db` to `db/init.sql` (if deploying standalone `hrms-service`).
2. **Gateway & SSO Route Registration:** Register `HR` module (`/api/hr/**`) in `ERP_System` `ModuleBootstrap` and `FeatureBootstrap`.
3. **Account Service GL Endpoint:** Add `POST /api/account/integration/payroll/journals` in `account-main` reusing `SourceModule.PAYROLL`.
4. **Shared Secret Alignment:** Align `WORKFLOW_CALLBACK_SECRET`, `COMM_SERVICE_TOKEN`, and `erp.hr.security.master-key` (AES-256-GCM) in `.env` / secret manager.
5. **Communication Templates:** Add `HR_PAYSLIP_READY`, `HR_LEAVE_DECIDED`, and `HR_ATTENDANCE_ALERT` Thymeleaf templates to `communication-service`.
6. **Integration Test Suite (Phase 5):** Cover Auth deactivation, Payroll approval gating, duplicate/failed GL journal retry, Leave/Correction Workflow callbacks (duplicate/out-of-order), secure Payslip notification, Manufacturing reference validation, and cross-company isolation.
