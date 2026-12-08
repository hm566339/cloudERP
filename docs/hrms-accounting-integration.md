# HRMS Accounting Integration (`account-main`)

- **Ownership:** `hrms-service` owns payroll calculation; `account-main` owns `chart_of_account` and `gl_journal_entry` / `gl_journal_line`.
- **Existing Verified Contract:** `account-main` already defines `SourceModule.PAYROLL` ([SourceModule.java](file:///d:/final2/finalcode1/finalcode1/deploy-project/account-main/src/main/java/com/erp/account/modules/gljournal/enums/SourceModule.java)) and uses `POST /api/account/integration/manufacturing/journals` as its GL integration pattern.
- **Integration Gap:** `POST /api/account/integration/payroll/journals` does not exist yet in `account-main` and must be implemented backward-compatibly before live GL posting.
- **Posting & Reversal Model (`payroll_accounting_postings`):**
  - Supports `ORIGINAL`, `REVERSAL`, and `ADJUSTMENT` posting types.
  - Enforces `total_debit = total_credit AND total_debit >= 0`.
  - Prevents duplicate posting via `UNIQUE (company_id, idempotency_key)` and prevents duplicate reversals via partial unique index `uq_hrms_acct_single_reversal`.
  - Tracks `request_payload_hash`, `attempt_count`, `last_attempt_at`, `response_reference`, `external_journal_entry_id`, and `external_reversal_journal_entry_id`.
