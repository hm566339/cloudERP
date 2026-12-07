# 04. Account Module — System Default User Manual

## 1. Module Overview
The **Account** module (`account-main` + `ERP/src/features/account` & `ERP/src/features/finance`) is the double-entry General Ledger core. It manages **Chart of Accounts**, **Account Groups & Categories**, **Fiscal Years & Accounting Periods**, **GL Journal Entries & Lines**, **Credit Notes & Debit Notes**, **Bank Accounts, Transactions & Reconciliation**, and **Budgets**.

---

## 2. System Default Behavior
- **New Organization / Company:**
  - `workflow-service` provisions **4 active Account automation templates** in the `Account` folder (covering Credit Notes, Debit Notes, High-Value Journal Entries, and Monthly Financial Statement Digest).
  - Double-entry validation requires balanced debits and credits on every posted `GlJournalEntry`, within an open `AccountingPeriod` and `FiscalYear`.
- **Sync to All Companies:**
  - `syncAllCompanies` provisions missing Account workflows and upgrades unmodified system clones across active companies.

---

## 3. Key Screens & Navigation

| Screen | Sidebar Label | Route (under `/company/:companyId/`) | Feature / Permission |
|---|---|---|---|
| Account Dashboard | `Accounts → Dashboard` | `accounts/dashboard` | `DASHBOARD` |
| Chart of Accounts | `Accounts → Masters → Chart of Accounts` | `accounts/masters/ledgers` | `CHART_OF_ACCOUNTS` (`READ`) |
| Account Groups | `Accounts → Masters → Account Groups` | `accounts/masters/account-groups` | `ACCOUNT_GROUPS` (`READ`) |
| Account Categories | `Accounts → Masters → Account Categories` | `accounts/masters/account-categories` | `ACCOUNT_CATEGORIES` (`READ`) |
| Accounting Periods | `Accounts → Masters → Accounting Periods` | `accounts/organization/accounting-periods` | `ACCOUNTING_PERIODS` (`READ`) |
| Fiscal Years | `Accounts → Masters → Fiscal Years` | `accounts/organization/financial-years` | `FISCAL_YEARS` (`READ`) |
| GL Journals | `Accounts → Transactions → GL Journals` | `accounts/transactions/journal` | `GL_JOURNALS` (`READ`) |
| GL Journal Lines | `Accounts → Transactions → GL Journal Lines` | `accounts/transactions/journal-lines` | `GL_JOURNAL_LINES` (`READ`) |
| Credit Notes | `Accounts → Transactions → Credit Notes` | `accounts/transactions/credit-notes` | `CREDIT_NOTES` (`READ`) |
| Debit Notes | `Accounts → Transactions → Debit Notes` | `accounts/transactions/debit-notes` | `DEBIT_NOTES` (`READ`) |
| Bank Accounts | `Accounts → Bank → Bank Accounts` | `accounts/masters/bank-accounts` | `BANK_ACCOUNTS` (`READ`) |
| Bank Transactions | `Accounts → Bank → Bank Transactions` | `accounts/transactions/banking` | `BANK_TRANSACTIONS` (`READ`) |
| Bank Reconciliation | `Accounts → Bank → Bank Reconciliation` | `accounts/transactions/bank-reconciliation` | `BANK_RECONCILIATION` (`READ`) |
| Budget Headers / Lines | `Accounts → Budget` | `accounts/budget/budget-headers`, `accounts/budget/budget-lines` | `BUDGET_HEADERS`, `BUDGET_LINES` |

---

## 4. Step-by-Step User Workflows

### 4.1 Fiscal Year & Accounting Period Setup
1. Open `accounts/organization/financial-years` (`FiscalYears`) and create/verify the active Fiscal Year.
2. Open `accounts/organization/accounting-periods` (`AccountingPeriods`) to ensure the current month/period is `OPEN` before posting journals or invoices.

### 4.2 Manual GL Journal Entry
1. Navigate to `accounts/transactions/journal` (`JournalEntries`).
2. Create a Journal Entry with balanced Debit and Credit lines referencing active Chart of Accounts ledgers (`accounts/masters/ledgers`).
3. Post the Journal Entry. Entries exceeding `100000` trigger `JOURNAL_ENTRY_POSTED` Finance Review Alerts.

### 4.3 Credit Notes, Debit Notes & Bank Reconciliation
1. Issue **Credit Notes** (`CreditNotes`) for customer returns/adjustments or **Debit Notes** (`DebitNotes`) for vendor adjustments (`> 50000` routes to Finance Manager approval).
2. Import or record **Bank Transactions** (`BankTransactionsManagement`) and match against GL entries in **Bank Reconciliation** (`BankReconciliation`).

---

## 5. Automation & Approval Touchpoints (`workflow-service`)

| Template Key | Workflow Name | Trigger Event / Schedule | Default Behavior |
|---|---|---|---|
| `CREDIT_NOTE_APPROVAL_FLOW` | ERP Credit Note -> Finance Approval & Alert | `CREDIT_NOTE_CREATED` | Routes high-value Credit Notes (`> 50000`) to Finance Manager approval; notifies Accounts for standard notes. |
| `DEBIT_NOTE_APPROVAL_FLOW` | ERP Debit Note -> Finance Approval & Alert | `DEBIT_NOTE_CREATED` | Routes high-value Debit Notes (`> 50000`) to Finance Manager approval; notifies Accounts for standard notes. |
| `JOURNAL_ENTRY_POSTED_ALERT` | ERP High-Value Journal Entry -> Finance Review Alert | `JOURNAL_ENTRY_POSTED` | Alerts Finance Manager and Accounts & Billing when a posted GL Journal Entry exceeds `100000`. |
| `MONTHLY_FINANCIAL_STATEMENT_DIGEST` | ERP Monthly Financial Statement Digest | Schedule (`0 9 1 * *`, `Asia/Kolkata`) | Monthly reminder on the 1st at 09:00 IST for Finance & Owner to review Trial Balance, P&L, Balance Sheet, and Cash Flow. |

---

## 6. Common Edge Cases / Troubleshooting
- **Posting blocked by closed period:** `AccountingPeriodServiceImpl` rejects postings into `CLOSED` or `LOCKED` periods. Reopen the period or post with a date in an `OPEN` period.
- **Unbalanced Journal Entry:** Total Debit must strictly equal Total Credit before posting.
