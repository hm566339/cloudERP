-- ==============================================================================
-- V9: Partial Unique Index on payroll_runs (allow recreating soft-deleted runs)
-- ==============================================================================

ALTER TABLE payroll_runs DROP CONSTRAINT IF EXISTS uq_hrms_payroll_period_run;

CREATE UNIQUE INDEX IF NOT EXISTS uq_hrms_payroll_period_run
    ON payroll_runs (company_id, payroll_year, payroll_month, run_type, run_number)
    WHERE is_deleted = FALSE;
