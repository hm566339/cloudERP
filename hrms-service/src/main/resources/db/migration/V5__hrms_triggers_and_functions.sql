-- ==============================================================================
-- V5: PostgreSQL 16 Functions & Triggers
--   1. Auto-update updated_at on mutable tables
--   2. Enforce payroll snapshot presence on finalization & immutability afterward
--   3. Prevent deletion of finalized/approved/paid payroll runs & items
--   4. Block face verification if employee consent is withdrawn
-- ==============================================================================

CREATE OR REPLACE FUNCTION hr_set_updated_at()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- Apply updated_at trigger to mutable tables
DO $$
DECLARE
    tbl TEXT;
BEGIN
    FOREACH tbl IN ARRAY ARRAY[
        'branches', 'departments', 'designations', 'shifts', 'employees',
        'employee_profiles', 'employee_emergency_contacts', 'employee_documents',
        'employee_shifts', 'attendance_records', 'attendance_corrections',
        'face_recognition_cameras', 'employee_face_profiles', 'biometric_devices',
        'employee_biometric_mappings', 'leave_policies', 'leave_types', 'leave_balances',
        'leave_applications', 'holidays', 'statutory_rule_configs', 'salary_components',
        'salary_structures', 'salary_structure_components', 'employee_salaries',
        'employee_salary_components', 'overtime_records', 'salary_advances',
        'employee_loans', 'payroll_runs', 'fnf_settlements', 'payroll_items',
        'payroll_accounting_postings', 'hr_company_settings', 'hr_requests',
        'workforce_allocations'
    ]
    LOOP
        EXECUTE format('DROP TRIGGER IF EXISTS trg_%I_updated_at ON %I;', tbl, tbl);
        EXECUTE format('CREATE TRIGGER trg_%I_updated_at BEFORE UPDATE ON %I FOR EACH ROW EXECUTE FUNCTION hr_set_updated_at();', tbl, tbl);
    END LOOP;
END $$;

-- Protect finalized payroll_runs from mutation or deletion
CREATE OR REPLACE FUNCTION hr_protect_finalized_payroll_run()
RETURNS TRIGGER AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        IF OLD.status IN ('APPROVED', 'PAID') THEN
            RAISE EXCEPTION 'Cannot delete finalized payroll run (id=%, status=%)', OLD.id, OLD.status;
        END IF;
        RETURN OLD;
    END IF;

    IF OLD.status IN ('APPROVED', 'PAID') THEN
        IF NEW.is_deleted = TRUE AND OLD.is_deleted = FALSE THEN
            RAISE EXCEPTION 'Cannot soft-delete finalized payroll run (id=%)', OLD.id;
        END IF;
        IF NEW.total_gross IS DISTINCT FROM OLD.total_gross
           OR NEW.total_deductions IS DISTINCT FROM OLD.total_deductions
           OR NEW.total_net IS DISTINCT FROM OLD.total_net
           OR NEW.payroll_month IS DISTINCT FROM OLD.payroll_month
           OR NEW.payroll_year IS DISTINCT FROM OLD.payroll_year THEN
            RAISE EXCEPTION 'Cannot mutate monetary/period totals of finalized payroll run (id=%)', OLD.id;
        END IF;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_payroll_run_protect
    BEFORE UPDATE OR DELETE ON payroll_runs
    FOR EACH ROW EXECUTE FUNCTION hr_protect_finalized_payroll_run();

-- Enforce snapshots at finalization & protect finalized payroll_items
CREATE OR REPLACE FUNCTION hr_protect_finalized_payroll_item()
RETURNS TRIGGER AS $$
DECLARE
    run_status payroll_run_status_enum;
BEGIN
    SELECT status INTO run_status FROM payroll_runs WHERE id = COALESCE(NEW.payroll_run_id, OLD.payroll_run_id);

    IF TG_OP = 'DELETE' THEN
        IF OLD.finalized_at IS NOT NULL OR run_status IN ('APPROVED', 'PAID') THEN
            RAISE EXCEPTION 'Cannot delete finalized payroll item (id=%)', OLD.id;
        END IF;
        RETURN OLD;
    END IF;

    IF NEW.finalized_at IS NOT NULL THEN
        IF NEW.salary_snapshot_json IS NULL OR NEW.statutory_snapshot_json IS NULL
           OR NEW.salary_snapshot_hash IS NULL OR NEW.statutory_snapshot_hash IS NULL THEN
            RAISE EXCEPTION 'Finalizing payroll item (id=%) requires salary & statutory snapshots and hashes', NEW.id;
        END IF;
    END IF;

    IF OLD.finalized_at IS NOT NULL OR run_status IN ('APPROVED', 'PAID') THEN
        IF NEW.is_deleted = TRUE AND OLD.is_deleted = FALSE THEN
            RAISE EXCEPTION 'Cannot soft-delete finalized payroll item (id=%)', OLD.id;
        END IF;
        IF NEW.salary_snapshot_json IS DISTINCT FROM OLD.salary_snapshot_json
           OR NEW.statutory_snapshot_json IS DISTINCT FROM OLD.statutory_snapshot_json
           OR NEW.salary_snapshot_hash IS DISTINCT FROM OLD.salary_snapshot_hash
           OR NEW.statutory_snapshot_hash IS DISTINCT FROM OLD.statutory_snapshot_hash
           OR NEW.gross_earnings IS DISTINCT FROM OLD.gross_earnings
           OR NEW.total_deductions IS DISTINCT FROM OLD.total_deductions
           OR NEW.net_pay IS DISTINCT FROM OLD.net_pay THEN
            RAISE EXCEPTION 'Cannot mutate snapshots or monetary amounts on finalized payroll item (id=%)', OLD.id;
        END IF;
    END IF;

    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_payroll_item_protect
    BEFORE INSERT OR UPDATE OR DELETE ON payroll_items
    FOR EACH ROW EXECUTE FUNCTION hr_protect_finalized_payroll_item();

-- Block MATCHED face verification logs when employee consent is withdrawn or inactive
CREATE OR REPLACE FUNCTION hr_block_withdrawn_face_verification()
RETURNS TRIGGER AS $$
DECLARE
    has_valid_consent BOOLEAN;
BEGIN
    IF NEW.verification_status = 'MATCHED' AND NEW.employee_id IS NOT NULL THEN
        SELECT EXISTS (
            SELECT 1 FROM employee_face_profiles
            WHERE company_id = NEW.company_id
              AND employee_id = NEW.employee_id
              AND is_active = TRUE
              AND is_deleted = FALSE
              AND consent_given = TRUE
              AND consent_withdrawn_at IS NULL
        ) INTO has_valid_consent;

        IF NOT has_valid_consent THEN
            RAISE EXCEPTION 'Cannot mark face verification MATCHED: employee (%) has no active consented face profile', NEW.employee_id;
        END IF;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_face_log_consent_guard
    BEFORE INSERT ON face_verification_logs
    FOR EACH ROW EXECUTE FUNCTION hr_block_withdrawn_face_verification();
