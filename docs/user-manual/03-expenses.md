# 03. Expenses Module — System Default User Manual

## 1. Module Overview
The **Expenses** module (`account-main` + `ERP/src/features/finance/pages/ExpenseTracking.jsx` + `ExpenseCategoriesManagement.jsx`) handles **Expense Categories**, **Expense Requests**, **Expense Claims**, **Employee Reimbursements**, and **Expense Attachments**, posting approved claims to the General Ledger.

---

## 2. System Default Behavior
- **New Organization / Company:**
  - `workflow-service` provisions **4 active Expenses automation templates** in the `Expenses` folder.
  - `ExpenseRequestWorkflowAdapter` connects Expense Requests to the `workflow-service` approval engine.
- **Sync to All Companies:**
  - `syncAllCompanies` provisions missing Expense workflows to existing tenants and upgrades unmodified system clones.

---

## 3. Key Screens & Navigation

| Screen | Sidebar Label | Route (under `/company/:companyId/`) | Feature / Permission |
|---|---|---|---|
| Expense Tracking (Requests, Claims, Reimbursements) | `Accounts → Transactions → Expense` | `accounts/transactions/expenses/requests` (legacy alias: `finance/expenses`) | `EXPENSES` (`READ`) |
| Expense Categories | `Accounts → Masters → Expense Categories` | `accounts/masters/expense-categories` | `EXPENSE_CATEGORIES` (`READ`) |
| Approval Requests | `Workflow & Approvals → Approval Requests` | `workflows/approvals` | `WORKFLOW_TASKS` (`READ`) |

---

## 4. Step-by-Step User Workflows

### 4.1 Configure Expense Categories
1. Navigate to `accounts/masters/expense-categories` (`ExpenseCategoriesManagement`).
2. Create or edit categories (linked to Expense GL accounts in Chart of Accounts).

### 4.2 Submit & Approve an Expense Request
1. Open `accounts/transactions/expenses/requests` (`ExpenseTracking`).
2. Click **New Expense Request**, select Expense Category, amount, description, and upload supporting receipts (`ExpenseAttachmentController`).
3. Submit the request (`EXPENSE_REQUEST_CREATED`).
   - Amounts `<= 25000` trigger confirmation notifications.
   - Amounts `> 25000` route to Finance Manager approval in `workflows/approvals`.

### 4.3 Expense Claims & Reimbursements
1. Convert or submit **Expense Claims** (`ExpenseClaimController`) for ledger posting (`EXPENSE_APPROVED`).
2. Submit **Reimbursements** (`ReimbursementController`) for employee payouts (`REIMBURSEMENT_REQUESTED`). Requests `> 15000` route to Finance Manager approval before payout.

---

## 5. Automation & Approval Touchpoints (`workflow-service`)

| Template Key | Workflow Name | Trigger Event | Default Behavior |
|---|---|---|---|
| `EXPENSE_REQUEST_APPROVAL_FLOW` | ERP Expense Request -> Finance Approval Flow | `EXPENSE_REQUEST_CREATED` | Routes high-value requests (`> 25000`) to Finance Manager approval; sends confirmation for standard requests. |
| `EXPENSE_REQUEST_REJECTED_NOTIFY` | ERP Expense Request Rejected -> Requester Alert | `EXPENSE_REQUEST_REJECTED` | Notifies submitter with rejection reason. |
| `EXPENSE_APPROVED_FINANCE_NOTIFY` | ERP Expense Approved -> Finance & Ledger Alert | `EXPENSE_APPROVED` | Notifies Accounts & Billing when an Expense Claim is approved and posted to GL. |
| `REIMBURSEMENT_APPROVAL_AND_PAYOUT_NOTIFY` | ERP Reimbursement -> Approval & Payout Alert | `REIMBURSEMENT_REQUESTED` | Routes high-value Reimbursements (`> 15000`) to Finance Manager approval; notifies Accounts for standard payouts. |

---

## 6. Common Edge Cases / Troubleshooting
- **Missing GL posting on Expense Claim:** Verify the selected Expense Category in `accounts/masters/expense-categories` is mapped to an active Expense ledger account and the current Accounting Period is open.
- **Attachment upload fails:** Check file size/type limits in `ExpenseAttachmentController` and ensure valid JWT/company context headers.
