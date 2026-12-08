-- ==============================================================================
-- V3: HRMS CHECK Constraints & PostgreSQL 16 btree_gist Exclusion Constraints
-- ==============================================================================

-- Employees: date chronology
ALTER TABLE employees
    ADD CONSTRAINT chk_emp_confirmation_date CHECK (confirmation_date IS NULL OR confirmation_date >= joining_date),
    ADD CONSTRAINT chk_emp_last_working_date CHECK (last_working_date IS NULL OR last_working_date >= joining_date),
    ADD CONSTRAINT chk_emp_resignation_date CHECK (resignation_date IS NULL OR resignation_date >= joining_date),
    ADD CONSTRAINT chk_emp_termination_date CHECK (termination_date IS NULL OR termination_date >= joining_date);

-- Shifts & Employee Shifts
ALTER TABLE shifts
    ADD CONSTRAINT chk_shift_grace_nonneg CHECK (grace_minutes >= 0),
    ADD CONSTRAINT chk_shift_break_nonneg CHECK (break_minutes >= 0),
    ADD CONSTRAINT chk_shift_half_day_pos CHECK (half_day_hours > 0),
    ADD CONSTRAINT chk_shift_full_day_ge_half CHECK (full_day_hours >= half_day_hours);

ALTER TABLE employee_shifts
    ADD CONSTRAINT chk_emp_shift_dates CHECK (effective_to IS NULL OR effective_to >= effective_from),
    ADD CONSTRAINT exc_emp_shift_primary_overlap EXCLUDE USING gist (
        company_id WITH =,
        employee_id WITH =,
        daterange(effective_from, COALESCE(effective_to, 'infinity'::date), '[]') WITH &&
    ) WHERE (is_primary = TRUE AND is_deleted = FALSE);

-- Attendance Records
ALTER TABLE attendance_records
    ADD CONSTRAINT chk_att_shift_window CHECK (shift_end_at IS NULL OR shift_start_at IS NULL OR shift_end_at > shift_start_at),
    ADD CONSTRAINT chk_att_working_hours CHECK (working_hours >= 0),
    ADD CONSTRAINT chk_att_overtime_hours CHECK (overtime_hours >= 0),
    ADD CONSTRAINT chk_att_late_mins CHECK (late_minutes >= 0),
    ADD CONSTRAINT chk_att_early_mins CHECK (early_departure_minutes >= 0),
    ADD CONSTRAINT chk_att_punch_count CHECK (total_punch_count >= 0);

-- Leave Applications & Balances
ALTER TABLE leave_applications
    ADD CONSTRAINT chk_leave_dates CHECK (to_date >= from_date),
    ADD CONSTRAINT chk_leave_total_days CHECK (total_days > 0),
    ADD CONSTRAINT exc_leave_approved_overlap EXCLUDE USING gist (
        company_id WITH =,
        employee_id WITH =,
        daterange(from_date, to_date, '[]') WITH &&
    ) WHERE (status = 'APPROVED' AND is_deleted = FALSE AND is_half_day = FALSE);

ALTER TABLE leave_balances
    ADD CONSTRAINT chk_leave_bal_used_nonneg CHECK (used_days >= 0),
    ADD CONSTRAINT chk_leave_bal_pending_nonneg CHECK (pending_days >= 0);

CREATE OR REPLACE FUNCTION hr_statutory_rule_key(rt statutory_rule_type_enum, sc VARCHAR)
RETURNS TEXT AS $$
    SELECT rt::text || ':' || COALESCE(sc, '');
$$ LANGUAGE SQL IMMUTABLE;

-- Statutory Rules & Employee Salaries
ALTER TABLE statutory_rule_configs
    ADD CONSTRAINT chk_stat_dates CHECK (effective_to IS NULL OR effective_to >= effective_from),
    ADD CONSTRAINT exc_stat_rule_overlap EXCLUDE USING gist (
        company_id WITH =,
        hr_statutory_rule_key(rule_type, state_code) WITH =,
        daterange(effective_from, COALESCE(effective_to, 'infinity'::date), '[]') WITH &&
    ) WHERE (is_active = TRUE AND is_deleted = FALSE);

ALTER TABLE employee_salaries
    ADD CONSTRAINT chk_emp_sal_dates CHECK (effective_to IS NULL OR effective_to >= effective_from),
    ADD CONSTRAINT chk_emp_sal_ctc CHECK (ctc_monthly >= 0),
    ADD CONSTRAINT chk_emp_sal_tds CHECK (tds_monthly_override >= 0),
    ADD CONSTRAINT exc_emp_sal_overlap EXCLUDE USING gist (
        company_id WITH =,
        employee_id WITH =,
        daterange(effective_from, COALESCE(effective_to, 'infinity'::date), '[]') WITH &&
    ) WHERE (is_deleted = FALSE);

ALTER TABLE employee_salary_components
    ADD CONSTRAINT chk_emp_sal_comp_amt CHECK (monthly_amount >= 0);

-- Overtime, Advances, Loans
ALTER TABLE overtime_records
    ADD CONSTRAINT chk_ot_hours CHECK (hours > 0),
    ADD CONSTRAINT chk_ot_mult CHECK (rate_multiplier > 0),
    ADD CONSTRAINT chk_ot_amt CHECK (amount >= 0);

ALTER TABLE salary_advances
    ADD CONSTRAINT chk_adv_amt CHECK (amount > 0),
    ADD CONSTRAINT chk_adv_rec CHECK (recovered_amount >= 0 AND recovered_amount <= amount);

ALTER TABLE employee_loans
    ADD CONSTRAINT chk_loan_principal CHECK (principal_amount > 0),
    ADD CONSTRAINT chk_loan_emi CHECK (emi_amount > 0),
    ADD CONSTRAINT chk_loan_tenure CHECK (tenure_months > 0),
    ADD CONSTRAINT chk_loan_outstanding CHECK (outstanding_amount >= 0),
    ADD CONSTRAINT chk_loan_interest CHECK (interest_rate >= 0);

ALTER TABLE loan_repayments
    ADD CONSTRAINT chk_lr_amt CHECK (amount > 0),
    ADD CONSTRAINT chk_lr_bal CHECK (balance_after >= 0);

-- Payroll Runs, Items & Accounting Postings
ALTER TABLE payroll_runs
    ADD CONSTRAINT chk_pr_month CHECK (payroll_month BETWEEN 1 AND 12),
    ADD CONSTRAINT chk_pr_year CHECK (payroll_year BETWEEN 2000 AND 2100),
    ADD CONSTRAINT chk_pr_period CHECK (period_end >= period_start),
    ADD CONSTRAINT chk_pr_totals CHECK (total_employees >= 0 AND total_gross >= 0 AND total_employer_contributions >= 0 AND total_deductions >= 0 AND total_net >= 0);

ALTER TABLE payroll_items
    ADD CONSTRAINT chk_pi_days CHECK (working_days > 0 AND present_days >= 0 AND absent_days >= 0 AND paid_leave_days >= 0 AND lwp_days >= 0 AND overtime_hours >= 0),
    ADD CONSTRAINT chk_pi_amounts CHECK (
        gross_earnings >= 0 AND pf_deduction >= 0 AND employer_pf_contribution >= 0
        AND esi_deduction >= 0 AND employer_esi_contribution >= 0 AND pt_deduction >= 0
        AND tds_deduction >= 0 AND lwf_employee_deduction >= 0 AND lwf_employer_contribution >= 0
        AND gratuity_accrual >= 0 AND lwp_deduction >= 0 AND advance_deduction >= 0
        AND loan_deduction >= 0 AND other_deductions >= 0 AND total_deductions >= 0 AND net_pay >= 0
    ),
    ADD CONSTRAINT chk_pi_net_arithmetic CHECK (net_pay = GREATEST(0, gross_earnings - total_deductions));

ALTER TABLE payroll_accounting_postings
    ADD CONSTRAINT chk_acct_post_balanced CHECK (total_debit = total_credit AND total_debit >= 0),
    ADD CONSTRAINT chk_acct_post_attempts CHECK (attempt_count >= 0);
