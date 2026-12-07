# 05. Report Module — System Default User Manual

## 1. Module Overview
The **Report** module (`account-main` reporting controllers + `ERP/src/features/reports` & `ERP/src/features/finance/pages`) provides real-time financial statements (**General Ledger**, **Trial Balance**, **Profit & Loss**, **Balance Sheet**, **Cash Flow**), **Receivables / Payables Aging**, **Budget Variance**, and **Inventory Reports**.

---

## 2. System Default Behavior
- **Workflow Folder Status (`Report`):**
  - Currently, `SystemAdminAutomationTemplateServiceImpl` seeds **0 built-in workflow templates** inside the `Report` folder.
  - Instead, the scheduled monthly financial statement reminder (`MONTHLY_FINANCIAL_STATEMENT_DIGEST`, cron `0 9 1 * *`) is seeded under the **`Account`** folder.
  - **Intended Default Flows / Placeholders for `Report`:**
    1. *Scheduled Weekly AR/AP Aging Digest* (`ReceivablesReport` / `PayablesReport` summary to Finance & Owner).
    2. *Month-End Close Financial Statement Pack* (moving or mirroring `MONTHLY_FINANCIAL_STATEMENT_DIGEST` into `Report`).
- **Sync to All Companies:**
  - Because `Report` has 0 active system templates today, `syncAllCompanies` performs no template cloning for `Report` unless SystemAdmin creates custom active templates assigned to the `Report` folder at `/super-admin/workflow-templates`.

---

## 3. Key Screens & Navigation

| Screen | Sidebar Label | Route (under `/company/:companyId/`) | Feature / Permission |
|---|---|---|---|
| Financial Reports Hub | — | `reports` | `REPORTS` (`READ`) |
| General Ledger | `Accounts → Reports → General Ledger` | `accounts/reports/ledger` | `GENERAL_LEDGER` (`READ`) |
| Trial Balance | `Accounts → Reports → Trial Balance` | `accounts/reports/trial-balance` (alias: `reports/tb`) | `REPORTS` (`READ`) |
| Profit & Loss | `Accounts → Reports → Profit & Loss` | `accounts/reports/profit-loss` (alias: `reports/pl`) | `REPORTS` (`READ`) |
| Balance Sheet | `Accounts → Reports → Balance Sheet` | `accounts/reports/balance-sheet` (alias: `reports/bs`) | `REPORTS` (`READ`) |
| Cash Flow | `Accounts → Reports → Cash Flow` | `accounts/reports/cash-flow` | `REPORTS` (`READ`) |
| Receivables Aging | — | `reports/receivables` | `REPORTS` (`READ`) |
| Payables Aging | — | `reports/payables` | `REPORTS` (`READ`) |
| Inventory Reports | `Inventory Management → Inventory Control → Inventory Reports` | `inventory/reports` | `INVENTORY_REPORTS` (`READ`) |

---

## 4. Step-by-Step User Workflows

### 4.1 Generate Financial Statements
1. Navigate to any statement under `Accounts → Reports` (e.g., `accounts/reports/trial-balance`, `profit-loss`, `balance-sheet`, `cash-flow`).
2. Select the **Fiscal Year**, **Date Range**, or **As-Of Date** filter.
3. Inspect ledger drill-downs (`LedgerView` / `JournalLinesByAccount`) or export the report.

### 4.2 Review Receivables & Payables Aging
1. Open `reports/receivables` (`ReceivablesReport`) or `reports/payables` (`PayablesReport`).
2. Filter by customer/vendor or overdue bucket to identify collections and upcoming supplier dues.

---

## 5. Automation & Approval Touchpoints (`workflow-service`)
- **Active in `Report` folder:** None (0 built-in templates).
- **Related template in `Account` folder:** `MONTHLY_FINANCIAL_STATEMENT_DIGEST` (`SCHEDULE`: `0 9 1 * *`, `Asia/Kolkata`), reminding Finance & Owner to review Trial Balance, Profit & Loss, Balance Sheet, and Cash Flow.
- **SystemAdmin Customization:** SystemAdmins can add custom scheduled report templates under the `Report` folder in `/super-admin/workflow-templates` and click **Sync to All Companies**.

---

## 6. Common Edge Cases / Troubleshooting
- **Trial Balance shows zero or missing transactions:** Ensure invoices/journals are **Posted** (not `DRAFT`) and fall within the selected date range/fiscal year.
- **Balance Sheet out of balance:** Check `TrialBalanceAggregationRepositoryImpl` / unclosed prior fiscal year retained earnings.
