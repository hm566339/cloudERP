# HRMS Payroll Snapshot & Immutability Policy

- **Authoritative Salary Inputs:** `payroll_items` references `salary_revision_id -> employee_salaries(company_id, id)` and stores `calculation_version`, `calculation_inputs_json`, `salary_snapshot_json`, `statutory_snapshot_json`, `salary_snapshot_hash`, `statutory_snapshot_hash`, `calculated_at`, and `finalized_at`.
- **Draft vs Finalized Lifecycle:**
  - `DRAFT` / `PROCESSING` payroll runs and items (`finalized_at IS NULL`) may be recalculated freely.
  - Setting `finalized_at` on `payroll_items` requires non-null `salary_snapshot_json`, `statutory_snapshot_json`, `salary_snapshot_hash`, and `statutory_snapshot_hash` (enforced by `trg_payroll_item_protect`).
  - Once `finalized_at IS NOT NULL` or `payroll_runs.status IN ('APPROVED', 'PAID')`, PostgreSQL triggers `trg_payroll_run_protect` and `trg_payroll_item_protect` reject any `UPDATE` to monetary totals/snapshots and any `DELETE` or soft-delete (`is_deleted = TRUE`).
- **Corrections:** Post-approval corrections must use a new `ADJUSTMENT` or `OFF_CYCLE` `payroll_runs` entry and a `REVERSAL` / `ADJUSTMENT` entry in `payroll_accounting_postings`.
- **India Statutory Disclaimer:** Statutory rates/slabs (PF, ESI, PT, TDS, LWF, Gratuity) are stored in effective-dated `statutory_rule_configs.rule_config_json` and must be reviewed by qualified payroll/tax counsel before production activation.
