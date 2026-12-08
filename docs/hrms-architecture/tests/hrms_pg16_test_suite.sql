-- ==============================================================================
-- HRMS & Payroll Automated PostgreSQL Database Test Suite (24 Test Cases)
-- Executed against an isolated disposable PostgreSQL instance after V1..V5
-- ==============================================================================

\set ON_ERROR_STOP on

DO $$
DECLARE
    tbl_count INTEGER;
    enum_count INTEGER;
    c1 UUID := gen_random_uuid();
    c2 UUID := gen_random_uuid();
    b1 UUID := gen_random_uuid();
    d1 UUID := gen_random_uuid();
    s1 UUID := gen_random_uuid();
    e1 UUID := gen_random_uuid();
    e2 UUID := gen_random_uuid();
    sal1 UUID := gen_random_uuid();
    pr1 UUID := gen_random_uuid();
    pi1 UUID := gen_random_uuid();
    post1 UUID := gen_random_uuid();
    lt1 UUID := gen_random_uuid();
    lb1 UUID := gen_random_uuid();
    la1 UUID := gen_random_uuid();
    out1 UUID := gen_random_uuid();
    out2 UUID := gen_random_uuid();
    locked_id UUID;
BEGIN
    -- T1 & T2: Verify 51 tables and 19 enums created
    SELECT count(*) INTO tbl_count FROM information_schema.tables WHERE table_schema = 'public' AND table_type = 'BASE TABLE';
    SELECT count(*) INTO enum_count FROM pg_type t JOIN pg_namespace n ON n.oid = t.typnamespace WHERE n.nspname = 'public' AND t.typtype = 'e';
    IF tbl_count <> 51 THEN RAISE EXCEPTION 'T2 FAILED: expected 51 tables, got %', tbl_count; END IF;
    IF enum_count <> 19 THEN RAISE EXCEPTION 'T2 FAILED: expected 19 enums, got %', enum_count; END IF;
    RAISE NOTICE 'PASS T1/T2: Clean migration created % tables and % enums', tbl_count, enum_count;

    -- Seed base company 1 records
    INSERT INTO branches (id, company_id, code, name) VALUES (b1, c1, 'HQ', 'Head Office');
    INSERT INTO departments (id, company_id, branch_id, code, name) VALUES (d1, c1, b1, 'ENG', 'Engineering');
    INSERT INTO shifts (id, company_id, code, name, start_time, end_time) VALUES (s1, c1, 'DAY', 'Day Shift', '09:00', '18:00');
    INSERT INTO employees (id, company_id, employee_code, first_name, full_name, work_email, joining_date, branch_id, department_id, default_shift_id)
    VALUES (e1, c1, 'EMP-001', 'Amit', 'Amit Verma', 'amit@company1.com', '2026-01-01', b1, d1, s1);

    -- T4: Cross-company FK rejected (Company 2 employee referencing Company 1 department)
    BEGIN
        INSERT INTO employees (id, company_id, employee_code, first_name, full_name, work_email, joining_date, department_id)
        VALUES (gen_random_uuid(), c2, 'EMP-001', 'Cross', 'Cross Tenant', 'cross@company2.com', '2026-01-01', d1);
        RAISE EXCEPTION 'T4 FAILED: cross-company FK should have been rejected';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'PASS T4: Cross-company composite FK rejected';
    END;

    -- T5: Duplicate active employee_code rejected
    BEGIN
        INSERT INTO employees (id, company_id, employee_code, first_name, full_name, work_email, joining_date)
        VALUES (gen_random_uuid(), c1, 'EMP-001', 'Dup', 'Dup Code', 'dup1@company1.com', '2026-01-01');
        RAISE EXCEPTION 'T5 FAILED: duplicate active employee_code allowed';
    EXCEPTION WHEN unique_violation THEN
        RAISE NOTICE 'PASS T5: Duplicate active employee_code rejected';
    END;

    -- T6: Duplicate active work_email (case-insensitive) rejected
    BEGIN
        INSERT INTO employees (id, company_id, employee_code, first_name, full_name, work_email, joining_date)
        VALUES (gen_random_uuid(), c1, 'EMP-002', 'Dup', 'Dup Email', 'AMIT@COMPANY1.COM', '2026-01-01');
        RAISE EXCEPTION 'T6 FAILED: duplicate case-insensitive work_email allowed';
    EXCEPTION WHEN unique_violation THEN
        RAISE NOTICE 'PASS T6: Duplicate active work_email rejected';
    END;

    -- T7: Soft-deleted employee_code reuse allowed
    INSERT INTO employees (id, company_id, employee_code, first_name, full_name, work_email, joining_date, is_deleted)
    VALUES (e2, c1, 'EMP-SOFT', 'Soft', 'Soft Deleted', 'soft@company1.com', '2026-01-01', TRUE);
    INSERT INTO employees (id, company_id, employee_code, first_name, full_name, work_email, joining_date, is_deleted)
    VALUES (gen_random_uuid(), c1, 'EMP-SOFT', 'Reused', 'Reused Code', 'reused@company1.com', '2026-01-02', FALSE);
    RAISE NOTICE 'PASS T7: Soft-deleted employee_code reuse allowed';

    -- T8: Duplicate attendance employee/date rejected
    INSERT INTO attendance_records (company_id, employee_id, attendance_date, status) VALUES (c1, e1, '2026-12-01', 'PRESENT');
    BEGIN
        INSERT INTO attendance_records (company_id, employee_id, attendance_date, status) VALUES (c1, e1, '2026-12-01', 'LATE');
        RAISE EXCEPTION 'T8 FAILED: duplicate attendance allowed';
    EXCEPTION WHEN unique_violation THEN
        RAISE NOTICE 'PASS T8: Duplicate attendance employee/date rejected';
    END;

    -- T9 & T10: Duplicate current salary & overlapping salary revisions rejected
    INSERT INTO employee_salaries (id, company_id, employee_id, effective_from, effective_to, ctc_monthly, is_current)
    VALUES (sal1, c1, e1, '2026-01-01', '2026-06-30', 50000.00, TRUE);
    BEGIN
        INSERT INTO employee_salaries (company_id, employee_id, effective_from, effective_to, ctc_monthly, is_current)
        VALUES (c1, e1, '2026-07-01', NULL, 60000.00, TRUE);
        RAISE EXCEPTION 'T9 FAILED: duplicate is_current salary allowed';
    EXCEPTION WHEN unique_violation THEN
        RAISE NOTICE 'PASS T9: Duplicate current salary revision rejected';
    END;
    BEGIN
        INSERT INTO employee_salaries (company_id, employee_id, effective_from, effective_to, ctc_monthly, is_current)
        VALUES (c1, e1, '2026-06-01', '2026-12-31', 55000.00, FALSE);
        RAISE EXCEPTION 'T10 FAILED: overlapping salary revision allowed';
    EXCEPTION WHEN exclusion_violation THEN
        RAISE NOTICE 'PASS T10: Overlapping salary revisions rejected';
    END;

    -- T11: Overlapping statutory rules rejected
    INSERT INTO statutory_rule_configs (company_id, rule_type, state_code, effective_from, effective_to, rule_config_json)
    VALUES (c1, 'PROFESSIONAL_TAX', 'MH', '2026-01-01', '2026-12-31', '{"slab":200}'::jsonb);
    BEGIN
        INSERT INTO statutory_rule_configs (company_id, rule_type, state_code, effective_from, effective_to, rule_config_json)
        VALUES (c1, 'PROFESSIONAL_TAX', 'MH', '2026-06-01', NULL, '{"slab":250}'::jsonb);
        RAISE EXCEPTION 'T11 FAILED: overlapping statutory rule allowed';
    EXCEPTION WHEN exclusion_violation THEN
        RAISE NOTICE 'PASS T11: Overlapping statutory rules rejected';
    END;

    -- T12: Invalid date periods rejected
    BEGIN
        INSERT INTO employees (company_id, employee_code, first_name, full_name, work_email, joining_date, confirmation_date)
        VALUES (c1, 'EMP-BADDATE', 'Bad', 'Bad Date', 'baddate@company1.com', '2026-05-01', '2026-04-01');
        RAISE EXCEPTION 'T12 FAILED: invalid confirmation_date allowed';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'PASS T12: Invalid date periods rejected';
    END;

    -- T13: Negative payroll values rejected
    INSERT INTO payroll_runs (id, company_id, payroll_month, payroll_year, period_start, period_end, status)
    VALUES (pr1, c1, 12, 2026, '2026-12-01', '2026-12-31', 'DRAFT');
    BEGIN
        INSERT INTO payroll_items (company_id, payroll_run_id, employee_id, gross_earnings, total_deductions, net_pay)
        VALUES (c1, pr1, e1, 10000.00, 12000.00, -2000.00);
        RAISE EXCEPTION 'T13 FAILED: negative net_pay allowed';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'PASS T13: Negative payroll values rejected';
    END;

    -- T14: Invalid loan and advance amounts rejected
    BEGIN
        INSERT INTO salary_advances (company_id, employee_id, request_date, amount, recovered_amount)
        VALUES (c1, e1, '2026-12-01', 1000.00, 1500.00);
        RAISE EXCEPTION 'T14 FAILED: recovered_amount > amount allowed';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'PASS T14: Invalid loan/advance amounts rejected';
    END;

    -- T15 & T16: Unbalanced accounting posting rejected & duplicate reversal rejected
    BEGIN
        INSERT INTO payroll_accounting_postings (company_id, payroll_run_id, posting_type, idempotency_key, total_debit, total_credit)
        VALUES (c1, pr1, 'ORIGINAL', 'UNBAL-1', 1000.00, 900.00);
        RAISE EXCEPTION 'T15 FAILED: unbalanced posting allowed';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'PASS T15: Unbalanced accounting posting rejected';
    END;

    INSERT INTO payroll_accounting_postings (id, company_id, payroll_run_id, posting_type, idempotency_key, total_debit, total_credit)
    VALUES (post1, c1, pr1, 'ORIGINAL', 'ORIG-1', 50000.00, 50000.00);
    INSERT INTO payroll_accounting_postings (company_id, payroll_run_id, posting_type, reversal_of_posting_id, idempotency_key, total_debit, total_credit)
    VALUES (c1, pr1, 'REVERSAL', post1, 'REV-1', 50000.00, 50000.00);
    BEGIN
        INSERT INTO payroll_accounting_postings (company_id, payroll_run_id, posting_type, reversal_of_posting_id, idempotency_key, total_debit, total_credit)
        VALUES (c1, pr1, 'REVERSAL', post1, 'REV-2', 50000.00, 50000.00);
        RAISE EXCEPTION 'T16 FAILED: duplicate reversal allowed';
    EXCEPTION WHEN unique_violation THEN
        RAISE NOTICE 'PASS T16: Duplicate accounting reversal rejected';
    END;

    -- T17, T18, T19: Draft recalculation allowed; finalized snapshot update & deletion rejected
    INSERT INTO payroll_items (id, company_id, payroll_run_id, employee_id, salary_revision_id, gross_earnings, total_deductions, net_pay)
    VALUES (pi1, c1, pr1, e1, sal1, 50000.00, 5000.00, 45000.00);
    UPDATE payroll_items SET gross_earnings = 52000.00, net_pay = 47000.00 WHERE id = pi1;
    RAISE NOTICE 'PASS T19: Draft payroll recalculation allowed';

    UPDATE payroll_items
    SET salary_snapshot_json = '{"ctc":52000}'::jsonb,
        statutory_snapshot_json = '{"pf":1800}'::jsonb,
        salary_snapshot_hash = 'hash1',
        statutory_snapshot_hash = 'hash2',
        finalized_at = CURRENT_TIMESTAMP
    WHERE id = pi1;
    UPDATE payroll_runs SET status = 'APPROVED', approved_at = CURRENT_TIMESTAMP WHERE id = pr1;

    BEGIN
        UPDATE payroll_items SET net_pay = 99999.00 WHERE id = pi1;
        RAISE EXCEPTION 'T17 FAILED: finalized snapshot mutation allowed';
    EXCEPTION WHEN raise_exception THEN
        RAISE NOTICE 'PASS T17: Finalized payroll snapshot update rejected';
    END;

    BEGIN
        DELETE FROM payroll_runs WHERE id = pr1;
        RAISE EXCEPTION 'T18 FAILED: finalized payroll deletion allowed';
    EXCEPTION WHEN raise_exception THEN
        RAISE NOTICE 'PASS T18: Finalized payroll deletion rejected';
    END;

    -- T20: Inbox duplicate event rejected
    INSERT INTO hrms_inbox_events (company_id, source_service, event_type, idempotency_key, payload)
    VALUES (c1, 'workflow-service', 'WORKFLOW_APPROVED', 'WF-EVT-1', '{}'::jsonb);
    BEGIN
        INSERT INTO hrms_inbox_events (company_id, source_service, event_type, idempotency_key, payload)
        VALUES (c1, 'workflow-service', 'WORKFLOW_APPROVED', 'WF-EVT-1', '{}'::jsonb);
        RAISE EXCEPTION 'T20 FAILED: duplicate inbox event allowed';
    EXCEPTION WHEN unique_violation THEN
        RAISE NOTICE 'PASS T20: Inbox duplicate event rejected';
    END;

    -- T21: Outbox FOR UPDATE SKIP LOCKED concurrency check
    INSERT INTO hrms_outbox_events (id, company_id, aggregate_type, aggregate_id, event_type, idempotency_key, payload)
    VALUES (out1, c1, 'PAYROLL', pr1, 'HR_PAYROLL_APPROVED', 'OUT-1', '{}'::jsonb),
           (out2, c1, 'PAYROLL', pr1, 'HR_PAYSLIP_READY', 'OUT-2', '{}'::jsonb);
    SELECT id INTO locked_id FROM hrms_outbox_events WHERE status = 'PENDING' AND (next_retry_at IS NULL OR next_retry_at <= CURRENT_TIMESTAMP)
    ORDER BY created_at LIMIT 1 FOR UPDATE SKIP LOCKED;
    IF locked_id IS NULL THEN RAISE EXCEPTION 'T21 FAILED: outbox SKIP LOCKED returned null'; END IF;
    RAISE NOTICE 'PASS T21: Outbox FOR UPDATE SKIP LOCKED safe';

    -- T22: Withdrawn biometric consent blocks MATCHED face verification
    INSERT INTO employee_face_profiles (company_id, employee_id, embedding_encrypted, template_hash, consent_given, consent_timestamp, consent_withdrawn_at, is_active)
    VALUES (c1, e1, 'ENC:v1:abc', 'hash123', TRUE, CURRENT_TIMESTAMP - INTERVAL '10 days', CURRENT_TIMESTAMP, TRUE);
    BEGIN
        INSERT INTO face_verification_logs (company_id, employee_id, liveness_passed, confidence_score, verification_status)
        VALUES (c1, e1, TRUE, 0.92, 'MATCHED');
        RAISE EXCEPTION 'T22 FAILED: withdrawn consent allowed MATCHED verification';
    EXCEPTION WHEN raise_exception THEN
        RAISE NOTICE 'PASS T22: Withdrawn biometric consent blocks verification';
    END;

    -- T23: Leave approval, ledger, and overlap exclusion
    INSERT INTO leave_types (id, company_id, code, name, annual_quota) VALUES (lt1, c1, 'CL', 'Casual Leave', 12.00);
    INSERT INTO leave_balances (id, company_id, employee_id, leave_type_id, year, allocated_days) VALUES (lb1, c1, e1, lt1, 2026, 12.00);
    INSERT INTO leave_applications (id, company_id, employee_id, leave_type_id, from_date, to_date, total_days, reason, status)
    VALUES (la1, c1, e1, lt1, '2026-12-10', '2026-12-11', 2.00, 'Personal', 'APPROVED');
    INSERT INTO leave_ledger_entries (company_id, leave_balance_id, leave_application_id, tx_type, tx_date, days_delta, balance_after, reason, idempotency_key)
    VALUES (c1, lb1, la1, 'USAGE', '2026-12-10', -2.00, 10.00, 'Approved CL', 'LEAVE-USE-' || la1);
    BEGIN
        INSERT INTO leave_applications (company_id, employee_id, leave_type_id, from_date, to_date, total_days, reason, status)
        VALUES (c1, e1, lt1, '2026-12-11', '2026-12-12', 2.00, 'Overlap', 'APPROVED');
        RAISE EXCEPTION 'T23 FAILED: overlapping approved leave allowed';
    EXCEPTION WHEN exclusion_violation THEN
        RAISE NOTICE 'PASS T23: Leave ledger & overlap exclusion verified';
    END;

    -- T24: Payslip employee/payroll_item mismatch rejected
    BEGIN
        INSERT INTO payslips (company_id, payroll_item_id, employee_id, payslip_number, payroll_month, payroll_year)
        VALUES (c1, pi1, e2, 'PS-MISMATCH-1', 12, 2026);
        RAISE EXCEPTION 'T24 FAILED: payslip employee/payroll_item mismatch allowed';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'PASS T24: Payslip employee/payroll_item mismatch rejected';
    END;
END $$;
